package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorMode
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlEditorDocumentCodec
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlParseResult
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.StashedRichContent
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.SurfaceMode

/** Replaces the whole body, resetting everything but the editor configuration. */
internal fun State.withNewContent(
    document: RichTextDocument,
    surfaceMode: SurfaceMode = SurfaceMode.WYSIWYG,
    rawHtmlText: String = "",
): State = State(
    document = document,
    rawHtmlText = rawHtmlText,
    surfaceMode = surfaceMode,
    editorMode = editorMode,
    incognitoKeyboardEnabled = incognitoKeyboardEnabled,
    useFixedWidthFont = useFixedWidthFont,
)

/** HTML the rich text editor can't represent is kept in the source surface so nothing gets lost. */
internal fun State.withHtmlContent(
    html: String,
    codec: HtmlEditorDocumentCodec,
    sanitizer: HtmlMessageBodySanitizer,
): State {
    if (editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED) {
        val plainText = codec.htmlToPlainText(sanitizer.sanitize(html))
        return withNewContent(plainTextDocument(plainText, editorMode))
    }

    val result = codec.parseHtml(html)
    return if (result.containsUnsupportedComplexHtml) {
        withNewContent(
            document = result.document,
            surfaceMode = SurfaceMode.RAW_HTML,
            rawHtmlText = result.sanitizedHtml,
        ).copy(containsComplexRawHtml = true)
    } else {
        withNewContent(result.document)
    }
}

internal fun State.withEditorMode(
    mode: MessageBodyEditorMode,
    codec: HtmlEditorDocumentCodec,
    sanitizer: HtmlMessageBodySanitizer,
): State {
    if (mode == editorMode) return this

    val plainText = if (surfaceMode == SurfaceMode.RAW_HTML) {
        codec.htmlToPlainText(sanitizer.sanitize(rawHtmlText))
    } else {
        document.toPlainText()
    }
    val cursor = if (surfaceMode == SurfaceMode.RAW_HTML) 0 else document.globalOffset(activeBlockIndex, selectionStart)
    val stashed = stashedRichContent

    return when {
        mode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED -> {
            val savedRich = stashed ?: StashedRichContent(
                document = document,
                rawHtmlText = rawHtmlText,
                surfaceMode = surfaceMode,
                containsComplexRawHtml = containsComplexRawHtml,
                lockedPlainText = plainText,
            )
            copy(editorMode = mode)
                .withNewContent(plainTextDocument(plainText, mode))
                .copy(stashedRichContent = savedRich)
                .withCursorPosition(cursor)
        }

        stashed != null && plainText == stashed.lockedPlainText -> {
            copy(editorMode = mode)
                .withNewContent(
                    document = stashed.document,
                    surfaceMode = stashed.surfaceMode,
                    rawHtmlText = stashed.rawHtmlText,
                )
                .copy(
                    containsComplexRawHtml = stashed.containsComplexRawHtml,
                    stashedRichContent = null,
                )
                .withCursorPosition(cursor)
        }

        else -> {
            copy(editorMode = mode)
                .withNewContent(plainTextDocument(plainText, mode))
                .withCursorPosition(cursor)
        }
    }
}

internal fun State.withCursorPosition(position: Int): State = if (surfaceMode == SurfaceMode.RAW_HTML) {
    val cursor = position.coerceIn(0, rawHtmlText.length)
    copy(selectionStart = cursor, selectionEnd = cursor, pendingInlineStyles = emptySet())
} else {
    val target = locatePosition(document.blocks.map { it.text }, position)
    copy(
        activeBlockIndex = target.blockIndex,
        selectionStart = target.offset,
        selectionEnd = target.offset,
        pendingInlineStyles = emptySet(),
    )
}

internal fun State.toRawHtmlSurface(codec: HtmlEditorDocumentCodec): State {
    val html = if (document.isEmpty()) "" else codec.serializeToHtml(document)
    return copy(
        surfaceMode = SurfaceMode.RAW_HTML,
        rawHtmlText = html,
        selectionStart = html.length,
        selectionEnd = html.length,
        pendingInlineStyles = emptySet(),
        containsComplexRawHtml = false,
    )
}

internal fun State.toWysiwygSurface(result: HtmlParseResult): State {
    val document = result.document.takeIf { it.blocks.isNotEmpty() } ?: RichTextDocument()
    return copy(
        surfaceMode = SurfaceMode.WYSIWYG,
        document = document,
        activeBlockIndex = 0,
        selectionStart = 0,
        selectionEnd = 0,
        showSimplifyHtmlWarningDialog = false,
        containsComplexRawHtml = false,
    )
}

/** Restores the content of [snapshot] while keeping the current configuration. */
internal fun State.restoredFrom(snapshot: State): State = copy(
    document = snapshot.document,
    rawHtmlText = snapshot.rawHtmlText,
    surfaceMode = snapshot.surfaceMode,
    activeBlockIndex = snapshot.activeBlockIndex,
    selectionStart = snapshot.selectionStart,
    selectionEnd = snapshot.selectionEnd,
    containsComplexRawHtml = snapshot.containsComplexRawHtml,
    pendingInlineStyles = emptySet(),
    showLinkDialog = false,
    showSimplifyHtmlWarningDialog = false,
)

/** Recalculates the values of the state that are derived from the document and selection. */
internal fun State.withDerivedValues(canUndo: Boolean, canRedo: Boolean): State {
    val block = document.blocks.getOrNull(activeBlockIndex)
    val from = minOf(selectionStart, selectionEnd)
    val to = maxOf(selectionStart, selectionEnd)
    val activeStyles = when {
        block == null || !isFormattingAvailable -> emptySet()
        from == to -> block.spans.stylesInheritedAt(from).toggledBy(pendingInlineStyles)
        else -> block.spans.stylesCovering(from, to)
    }
    return copy(
        activeInlineStyles = activeStyles,
        activeBlockType = block?.type ?: BlockType.Paragraph,
        canUndo = canUndo,
        canRedo = canRedo,
    )
}

internal fun State.hasRichContent(): Boolean = when {
    editorMode == MessageBodyEditorMode.PLAIN_TEXT_LOCKED -> false
    surfaceMode == SurfaceMode.RAW_HTML -> rawHtmlText.isNotBlank()
    else -> document.hasRichFormatting()
}
