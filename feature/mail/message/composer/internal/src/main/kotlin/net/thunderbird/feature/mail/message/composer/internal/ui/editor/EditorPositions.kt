package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument

internal data class BlockPosition(
    val blockIndex: Int,
    val offset: Int,
)

/** Maps an offset into [lines] joined by single line breaks to a line and an offset inside that line. */
internal fun locatePosition(lines: List<String>, offset: Int): BlockPosition {
    var remaining = offset.coerceAtLeast(0)
    lines.forEachIndexed { index, line ->
        if (remaining <= line.length) return BlockPosition(index, remaining)
        remaining -= line.length + 1
    }
    return BlockPosition(lines.lastIndex.coerceAtLeast(0), lines.lastOrNull()?.length ?: 0)
}

/** Inverse of [locatePosition] for the blocks of this document. */
internal fun RichTextDocument.globalOffset(blockIndex: Int, offset: Int): Int =
    blocks.take(blockIndex).sumOf { it.text.length + 1 } + offset

internal fun plainTextDocument(text: String, editorMode: MessageBodyEditorMode): RichTextDocument {
    val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
    return if (editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED) {
        RichTextDocument(blocks = listOf(RichTextBlock(text = normalized)))
    } else {
        RichTextDocument.fromPlainText(normalized)
    }
}

internal fun RichTextDocument.replaceBlocks(index: Int, replacement: List<RichTextBlock>): RichTextDocument =
    copy(blocks = blocks.take(index) + replacement + blocks.drop(index + 1))
