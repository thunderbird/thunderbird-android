package net.thunderbird.feature.mail.message.composer.internal.html

import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument

internal data class HtmlParseResult(
    val document: RichTextDocument,
    val sanitizedHtml: String,
    val containsUnsupportedComplexHtml: Boolean,
)

/**
 * Bidirectional codec converting between sanitized HTML fragments and [RichTextDocument].
 */
internal interface HtmlEditorDocumentCodec {
    fun parseHtml(html: String): HtmlParseResult

    fun serializeToHtml(document: RichTextDocument): String

    fun htmlToPlainText(html: String): String
}
