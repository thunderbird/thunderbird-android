package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineSpan
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.Event
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

internal val State.isFormattingAvailable: Boolean
    get() = editorMode == MessageBodyEditorMode.RICH_HTML_AVAILABLE && surfaceMode == SurfaceMode.WYSIWYG

private val State.selectionRange: IntRange
    get() = minOf(selectionStart, selectionEnd)..maxOf(selectionStart, selectionEnd)

internal fun State.applyFormatting(event: Event.FormattingEvent): State = when {
    !isFormattingAvailable -> this
    event is Event.ToggleInlineStyle -> toggleInlineStyle(event.style)
    event is Event.ToggleBlockType -> toggleBlockType(event.blockType)
    else -> clearFormatting()
}

private fun State.toggleInlineStyle(style: InlineStyle): State {
    val range = selectionRange
    return if (range.first == range.last) {
        copy(pendingInlineStyles = pendingInlineStyles.toggledBy(setOf(style)))
    } else {
        updateActiveBlock { block ->
            val spans = if (style in block.spans.stylesCovering(range.first, range.last)) {
                block.spans.removeStyles(range.first, range.last) { it == style }
            } else {
                (block.spans + InlineSpan(range.first, range.last, style)).normalized()
            }
            block.copy(spans = spans)
        }
    }
}

private fun State.toggleBlockType(type: BlockType): State {
    val current = document.blocks.getOrNull(activeBlockIndex)?.type
    val target = when {
        type is BlockType.Heading -> nextHeading(current)
        current == type -> BlockType.Paragraph
        else -> type
    }
    return changeBlockType(target)
}

private fun nextHeading(current: BlockType?): BlockType = when {
    current !is BlockType.Heading -> BlockType.Heading(BlockType.Heading.MIN_HEADING_LEVEL)
    current.level < BlockType.Heading.MAX_HEADING_LEVEL -> BlockType.Heading(current.level + 1)
    else -> BlockType.Paragraph
}

/** Clears the selected inline styles, or all formatting of the active block when nothing is selected. */
private fun State.clearFormatting(): State {
    val range = selectionRange
    val cleared = if (range.first == range.last) {
        changeBlockType(BlockType.Paragraph).updateActiveBlock { it.copy(spans = emptyList()) }
    } else {
        updateActiveBlock { it.copy(spans = it.spans.removeStyles(range.first, range.last)) }
    }
    return cleared.copy(pendingInlineStyles = emptySet())
}

/** The link under a collapsed cursor, if any. */
private fun State.linkAtCursor(): InlineSpan? {
    val range = selectionRange
    return document.blocks.getOrNull(activeBlockIndex)?.spans?.firstOrNull { span ->
        span.style is InlineStyle.Link &&
            if (range.first == range.last) {
                range.first > span.start && range.first <= span.end
            } else {
                range.first < span.end && range.last > span.start
            }
    }
}

private fun State.linkTargetRange(): IntRange {
    val range = selectionRange
    val link = linkAtCursor()
    return if (range.first == range.last && link != null) link.start..link.end else range
}

internal fun State.openLinkDialog(): State = if (isFormattingAvailable) {
    copy(
        showLinkDialog = true,
        linkDialogInitialUrl = (linkAtCursor()?.style as? InlineStyle.Link)?.url.orEmpty(),
        linkDialogError = false,
    )
} else {
    this
}

/** Links the selection or the link under the cursor to [url]. Without either, [url] is inserted as link text. */
internal fun State.applyLink(url: String): State {
    val range = linkTargetRange()
    val link = InlineStyle.Link(url)
    val closed = copy(showLinkDialog = false, linkDialogError = false)

    return if (range.first == range.last) {
        val end = range.first + url.length
        closed.updateActiveBlock { block ->
            val edit = TextEdit(start = range.first, removed = 0, inserted = url.length)
            block.copy(
                text = block.text.substring(0, range.first) + url + block.text.substring(range.first),
                spans = block.spans.applyEdit(edit, setOf(link)),
            )
        }.copy(selectionStart = end, selectionEnd = end)
    } else {
        closed.updateActiveBlock { block ->
            val withoutLinks = block.spans.removeStyles(range.first, range.last) { it is InlineStyle.Link }
            block.copy(spans = (withoutLinks + InlineSpan(range.first, range.last, link)).normalized())
        }
    }
}

internal fun State.removeLink(): State {
    val range = linkTargetRange()
    val closed = copy(showLinkDialog = false, linkDialogError = false)

    return if (isFormattingAvailable) {
        closed.updateActiveBlock { block ->
            block.copy(spans = block.spans.removeStyles(range.first, range.last) { it is InlineStyle.Link })
        }
    } else {
        closed
    }
}

private fun State.updateActiveBlock(transform: (RichTextBlock) -> RichTextBlock): State {
    val block = document.blocks.getOrNull(activeBlockIndex) ?: return this
    return copy(document = document.replaceBlocks(activeBlockIndex, listOf(transform(block))))
}
