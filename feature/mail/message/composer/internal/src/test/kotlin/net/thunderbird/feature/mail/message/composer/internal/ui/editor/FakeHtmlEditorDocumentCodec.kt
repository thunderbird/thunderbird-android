package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlEditorDocumentCodec
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlParseResult

/** Understands paragraphs only and treats tables as unsupported. */
internal class FakeHtmlEditorDocumentCodec : HtmlEditorDocumentCodec {
    override fun parseHtml(html: String): HtmlParseResult = HtmlParseResult(
        document = RichTextDocument.fromPlainText(htmlToPlainText(html)),
        sanitizedHtml = html,
        containsUnsupportedComplexHtml = "<table" in html,
    )

    override fun serializeToHtml(document: RichTextDocument): String =
        document.blocks.joinToString(separator = "") { "<p>${it.text}</p>" }

    override fun htmlToPlainText(html: String): String =
        html.replace("</p><p>", "\n").replace(Regex("<[^>]*>"), "")
}
