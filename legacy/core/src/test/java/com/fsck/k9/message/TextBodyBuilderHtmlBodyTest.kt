package com.fsck.k9.message

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import com.fsck.k9.mail.internet.TextBody
import com.fsck.k9.message.quote.InsertableHtmlContent
import com.fsck.k9.notification.FakePlatformConfigProvider
import kotlinx.coroutines.flow.Flow
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.preference.GeneralSettings
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.signature.HtmlSignatureSanitizer
import org.junit.Test

class TextBodyBuilderHtmlBodyTest {

    @Test
    fun `buildTextHtml without quoted text should wrap sanitized HTML body and record exact offsets`() {
        // Arrange
        val htmlBody = "<p>Hello <b>world</b></p>"
        val testSubject = createTestSubject(
            plainBody = "Hello world",
            htmlBody = htmlBody,
            includeQuotedText = false,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw = TextBodyBuilder.HTML_AND_BODY_START + htmlBody + TextBodyBuilder.HTML_AND_BODY_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml should sanitize HTML body before assembly`() {
        // Arrange
        val rawHtmlBody = "<p>Hello</p><script>alert(1)</script>"
        val sanitizedHtmlBody = "<p>Hello</p>"
        val testSubject = createTestSubject(
            plainBody = "Hello",
            htmlBody = rawHtmlBody,
            includeQuotedText = false,
            htmlBodySanitizer = FakeHtmlMessageBodySanitizer { sanitizedHtmlBody },
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        assertThat(body.rawText).contains(sanitizedHtmlBody)
        assertThat(body.rawText).doesNotContain("<script>")
        assertThat(extractComposedSlice(body)).isEqualTo(sanitizedHtmlBody)
    }

    @Test
    fun `buildTextHtml should fall back to plain text conversion when body sanitizer is null`() {
        // Arrange
        val testSubject = TextBodyBuilder(
            "Plain fallback",
            HtmlBodyTestFakeGeneralSettingsManager(),
            PassthroughFakeHtmlSignatureSanitizer(),
            TestLogger(),
        ).apply {
            setIncludeQuotedText(false)
            setAppendSignature(false)
            setHtmlMessageContent("<p>Ignored</p>")
        }

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        assertThat(body.rawText).contains("Plain fallback")
        assertThat(body.rawText).doesNotContain("<p>Ignored</p>")
    }

    @Test
    fun `buildTextHtml replying before quoted HTML with separator should place body first and record exact offsets`() {
        // Arrange
        val htmlBody = "<p>Top reply</p>"
        val quotedHtml = createQuotedHtml()
        val testSubject = createTestSubject(
            plainBody = "Top reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedTextHtml = quotedHtml,
            insertSeparator = true,
            replyAfterQuote = false,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw = QUOTED_HTML_START + htmlBody + "<br><br>" + QUOTED_HTML_BODY + QUOTED_HTML_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml replying after quoted HTML with separator should place body after separator`() {
        // Arrange
        val htmlBody = "<p>Bottom reply</p>"
        val quotedHtml = createQuotedHtml()
        val testSubject = createTestSubject(
            plainBody = "Bottom reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedTextHtml = quotedHtml,
            insertSeparator = true,
            replyAfterQuote = true,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw = QUOTED_HTML_START + QUOTED_HTML_BODY + "<br clear=\"all\">" + htmlBody + QUOTED_HTML_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml in draft mode before quote should suppress separators and record exact offsets`() {
        // Arrange
        val htmlBody = "<p>Draft reply</p>"
        val quotedHtml = createQuotedHtml()
        val testSubject = createTestSubject(
            plainBody = "Draft reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedTextHtml = quotedHtml,
            insertSeparator = false,
            replyAfterQuote = false,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw = QUOTED_HTML_START + htmlBody + QUOTED_HTML_BODY + QUOTED_HTML_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml in draft mode after quote should suppress separators and record exact offsets`() {
        // Arrange
        val htmlBody = "<p>Draft bottom</p>"
        val quotedHtml = createQuotedHtml()
        val testSubject = createTestSubject(
            plainBody = "Draft bottom",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedTextHtml = quotedHtml,
            insertSeparator = false,
            replyAfterQuote = true,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw = QUOTED_HTML_START + QUOTED_HTML_BODY + htmlBody + QUOTED_HTML_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml with HTML body and HTML signature should exclude signature from composed slice`() {
        // Arrange
        val htmlBody = "<p>Message body</p>"
        val htmlSignature = "<p>-- <i>Alice</i></p>"
        val testSubject = createTestSubject(
            plainBody = "Message body",
            htmlBody = htmlBody,
            includeQuotedText = false,
            appendSignature = true,
            signature = htmlSignature,
            signatureIsHtml = true,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw =
            TextBodyBuilder.HTML_AND_BODY_START + htmlBody + htmlSignature + TextBodyBuilder.HTML_AND_BODY_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml replying before quote with HTML signature before quote should preserve body offsets`() {
        // Arrange
        val htmlBody = "<p>Reply</p>"
        val htmlSignature = "<p>-- Alice</p>"
        val testSubject = createTestSubject(
            plainBody = "Reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedTextHtml = createQuotedHtml(),
            insertSeparator = true,
            replyAfterQuote = false,
            appendSignature = true,
            signature = htmlSignature,
            signatureIsHtml = true,
            signatureBeforeQuotedText = true,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        val expectedRaw =
            QUOTED_HTML_START + htmlBody + htmlSignature + "<br><br>" + QUOTED_HTML_BODY + QUOTED_HTML_END
        assertThat(body.rawText).isEqualTo(expectedRaw)
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml with plain quoted text and null quoted HTML should wrap plain quote in blockquote`() {
        // Arrange
        val htmlBody = "<p>Formatted reply</p>"
        val testSubject = createTestSubject(
            plainBody = "Formatted reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedText = "> Original line",
            quotedTextHtml = null,
            insertSeparator = true,
            replyAfterQuote = false,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        assertThat(body.rawText).contains("<blockquote class=\"gmail_quote\"")
        assertThat(body.rawText).contains("&gt; Original line")
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextHtml replying after plain quoted text with null quoted HTML should preserve body offsets`() {
        // Arrange
        val htmlBody = "<p>Bottom formatted reply</p>"
        val testSubject = createTestSubject(
            plainBody = "Bottom formatted reply",
            htmlBody = htmlBody,
            includeQuotedText = true,
            quotedText = "> Original line",
            quotedTextHtml = null,
            insertSeparator = true,
            replyAfterQuote = true,
        )

        // Act
        val body = testSubject.buildTextHtml()

        // Assert
        assertThat(body.rawText).contains("<blockquote class=\"gmail_quote\"")
        assertThat(body.rawText).contains("<br clear=\"all\">$htmlBody")
        assertThat(extractComposedSlice(body)).isEqualTo(htmlBody)
    }

    @Test
    fun `buildTextPlain should use plain body text even when HTML body is set`() {
        // Arrange
        val plainBody = "Plain body\r\nLine 2"
        val testSubject = createTestSubject(
            plainBody = plainBody,
            htmlBody = "<p><b>Rich</b> body</p>",
            includeQuotedText = false,
        )

        // Act
        val body = testSubject.buildTextPlain()

        // Assert
        assertThat(body.rawText).isEqualTo(plainBody)
        assertThat(body.rawText).doesNotContain("<b>")
        assertThat(extractComposedSlice(body)).isEqualTo(plainBody)
    }

    @Test
    fun `buildTextHtml should normalize LF newlines in HTML fragment to CRLF before computing draft offsets`() {
        // Arrange
        val lfHtmlBody = "<pre><code>line 1\nline 2\nline 3</code></pre>"
        val expectedCrlfHtmlBody = "<pre><code>line 1\r\nline 2\r\nline 3</code></pre>"
        val quotedHtml = createQuotedHtml()
        val testSubject = createTestSubject(
            plainBody = "line 1\nline 2\nline 3",
            htmlBody = lfHtmlBody,
            includeQuotedText = true,
            quotedTextHtml = quotedHtml,
            insertSeparator = false,
            replyAfterQuote = true,
        )

        // Act
        val body = testSubject.buildTextHtml()
        val simulatedImapSyncedRawText = body.rawText.replace("\r\n", "\n").replace("\n", "\r\n")
        val offset = checkNotNull(body.composedMessageOffset)
        val length = checkNotNull(body.composedMessageLength)
        val thawedSlice = simulatedImapSyncedRawText.substring(offset, offset + length)

        // Assert
        assertThat(thawedSlice).isEqualTo(expectedCrlfHtmlBody)
    }

    private fun extractComposedSlice(body: TextBody): String {
        val offset = checkNotNull(body.composedMessageOffset)
        val length = checkNotNull(body.composedMessageLength)
        return body.rawText.substring(offset, offset + length)
    }

    private fun createQuotedHtml(): InsertableHtmlContent {
        return InsertableHtmlContent().apply {
            setQuotedContent(StringBuilder(QUOTED_HTML_START + QUOTED_HTML_BODY + QUOTED_HTML_END))
            setHeaderInsertionPoint(QUOTED_HTML_START.length)
            footerInsertionPoint = QUOTED_HTML_START.length + QUOTED_HTML_BODY.length
        }
    }

    private fun createTestSubject(
        plainBody: String,
        htmlBody: String?,
        includeQuotedText: Boolean,
        quotedText: String? = null,
        quotedTextHtml: InsertableHtmlContent? = null,
        insertSeparator: Boolean = false,
        replyAfterQuote: Boolean = false,
        appendSignature: Boolean = false,
        signature: String? = null,
        signatureIsHtml: Boolean = false,
        signatureBeforeQuotedText: Boolean = false,
        htmlBodySanitizer: HtmlMessageBodySanitizer = FakeHtmlMessageBodySanitizer { it },
    ): TextBodyBuilder {
        return TextBodyBuilder(
            plainBody,
            HtmlBodyTestFakeGeneralSettingsManager(),
            PassthroughFakeHtmlSignatureSanitizer(),
            TestLogger(),
            htmlBodySanitizer,
        ).apply {
            setHtmlMessageContent(htmlBody)
            setIncludeQuotedText(includeQuotedText)
            setQuotedText(quotedText)
            setQuotedTextHtml(quotedTextHtml)
            setInsertSeparator(insertSeparator)
            setReplyAfterQuote(replyAfterQuote)
            setAppendSignature(appendSignature)
            setSignature(signature)
            setSignatureIsHtml(signatureIsHtml)
            setSignatureBeforeQuotedText(signatureBeforeQuotedText)
        }
    }

    private companion object {
        const val QUOTED_HTML_START = "<!DOCTYPE html><html><head></head><body>"
        const val QUOTED_HTML_BODY = "<blockquote>quoted</blockquote>"
        const val QUOTED_HTML_END = "</body></html>"
    }
}

private class FakeHtmlMessageBodySanitizer(
    private val transform: (String) -> String,
) : HtmlMessageBodySanitizer {
    override fun sanitize(html: String): String = transform(html)
}

private class PassthroughFakeHtmlSignatureSanitizer : HtmlSignatureSanitizer {
    override fun sanitize(html: String): String = html
}

private class HtmlBodyTestFakeGeneralSettingsManager(
    private var generalSettings: GeneralSettings = GeneralSettings(
        platformConfigProvider = FakePlatformConfigProvider(),
    ),
) : GeneralSettingsManager {
    @Deprecated("Use PreferenceManager<GeneralSettings>.getConfig() instead")
    override fun getSettings(): GeneralSettings = generalSettings

    @Deprecated("Use PreferenceManager<GeneralSettings>.getConfigFlow() instead")
    override fun getSettingsFlow(): Flow<GeneralSettings> = error("Not implemented")

    override fun save(config: GeneralSettings) {
        generalSettings = config
    }

    override fun getConfig(): GeneralSettings = generalSettings

    override fun getConfigFlow(): Flow<GeneralSettings> = error("Not implemented")
}
