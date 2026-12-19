package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State

internal fun State.editBlockText(event: Event.BlockTextChanged): State {
    val block = document.blocks.getOrNull(event.blockIndex) ?: return this
    val text = event.text.replace("\r", "")
    val cursor = event.selectionStart.coerceIn(0, text.length)
    val selected = copy(
        activeBlockIndex = event.blockIndex,
        selectionStart = cursor,
        selectionEnd = event.selectionEnd.coerceIn(0, text.length),
    )

    return when {
        text != block.text -> selected.applyTextChange(block, text)
        isSameSelection(selected) -> this
        else -> selected.copy(pendingInlineStyles = emptySet())
    }
}

private fun State.isSameSelection(other: State): Boolean =
    activeBlockIndex == other.activeBlockIndex &&
        selectionStart == other.selectionStart &&
        selectionEnd == other.selectionEnd

private fun State.applyTextChange(block: RichTextBlock, text: String): State {
    val edit = computeTextEdit(block.text, text, selectionStart)
    // Replaced text keeps the style of what it replaces, e.g. when the keyboard corrects a word.
    val baseStyles = if (edit.removed > 0) {
        block.spans.stylesCovering(edit.start, edit.start + 1)
    } else {
        block.spans.stylesInheritedAt(edit.start)
    }
    val updated = block.copy(
        text = text,
        spans = block.spans.applyEdit(edit, baseStyles.toggledBy(pendingInlineStyles)),
    )
    val keepsLineBreaks = editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED || block.type == BlockType.CodeBlock
    val consumed = copy(pendingInlineStyles = if (edit.inserted > 0) emptySet() else pendingInlineStyles)

    return when {
        keepsLineBreaks || '\n' !in text -> consumed.copy(
            document = document.replaceBlocks(activeBlockIndex, listOf(updated)),
        )

        // Pressing enter on an empty list item or quote leaves the list or quote.
        block.text.isEmpty() && text == "\n" && block.type != BlockType.Paragraph -> consumed.copy(
            document = document.replaceBlocks(activeBlockIndex, listOf(RichTextBlock.emptyParagraph())),
            selectionStart = 0,
            selectionEnd = 0,
        )

        else -> consumed.splitBlock(updated)
    }
}

private fun State.splitBlock(block: RichTextBlock): State {
    val lines = block.text.split('\n')
    var lineStart = 0
    val newBlocks = lines.mapIndexed { index, line ->
        val spans = block.spans.slice(lineStart, lineStart + line.length)
        lineStart += line.length + 1
        RichTextBlock(type = splitBlockType(block.type, lines, index), text = line, spans = spans)
    }
    val position = locatePosition(lines, selectionStart)

    return copy(
        document = document.replaceBlocks(activeBlockIndex, newBlocks),
        activeBlockIndex = activeBlockIndex + position.blockIndex,
        selectionStart = position.offset,
        selectionEnd = position.offset,
    )
}

/** Only list items and quotes continue on the next line. A heading moves down when a line is inserted above it. */
private fun splitBlockType(type: BlockType, lines: List<String>, index: Int): BlockType {
    val headingIndex = if (lines.size == 2 && lines[0].isEmpty() && lines[1].isNotEmpty()) 1 else 0
    return when {
        type !is BlockType.Heading -> type
        index == headingIndex -> type
        else -> BlockType.Paragraph
    }
}

internal fun State.backspaceAtStart(blockIndex: Int): State {
    val block = document.blocks.getOrNull(blockIndex) ?: return this
    val previous = document.blocks.getOrNull(blockIndex - 1)

    return when {
        editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED -> this

        block.type != BlockType.Paragraph ->
            copy(activeBlockIndex = blockIndex, selectionStart = 0, selectionEnd = 0)
                .changeBlockType(BlockType.Paragraph)

        previous == null -> this

        else -> {
            val merged = previous.copy(
                text = previous.text + block.text,
                spans = (
                    previous.spans + block.spans.map {
                        it.copy(start = it.start + previous.text.length, end = it.end + previous.text.length)
                    }
                    ).normalized(),
            )
            val blocks = document.blocks.take(blockIndex - 1) + merged + document.blocks.drop(blockIndex + 1)
            copy(
                document = document.copy(blocks = blocks),
                activeBlockIndex = blockIndex - 1,
                selectionStart = previous.text.length,
                selectionEnd = previous.text.length,
                pendingInlineStyles = emptySet(),
            )
        }
    }
}

/** Changes the type of the active block. A code block turned into something else is split into its lines. */
internal fun State.changeBlockType(type: BlockType): State {
    val block = document.blocks.getOrNull(activeBlockIndex) ?: return this

    return if (block.type == BlockType.CodeBlock && type != BlockType.CodeBlock && '\n' in block.text) {
        var lineStart = 0
        val lines = block.text.split('\n')
        val newBlocks = lines.map { line ->
            val spans = block.spans.slice(lineStart, lineStart + line.length)
            lineStart += line.length + 1
            RichTextBlock(type = type, text = line, spans = spans)
        }
        val position = locatePosition(lines, selectionStart)
        copy(
            document = document.replaceBlocks(activeBlockIndex, newBlocks),
            activeBlockIndex = activeBlockIndex + position.blockIndex,
            selectionStart = position.offset,
            selectionEnd = position.offset,
        )
    } else {
        copy(document = document.replaceBlocks(activeBlockIndex, listOf(block.copy(type = type))))
    }
}
