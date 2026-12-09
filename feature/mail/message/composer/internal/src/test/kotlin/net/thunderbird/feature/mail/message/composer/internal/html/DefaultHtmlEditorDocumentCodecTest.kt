package net.thunderbird.feature.mail.message.composer.internal.html

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineSpan
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument

class DefaultHtmlEditorDocumentCodecTest {

    private val testSubject = DefaultHtmlEditorDocumentCodec(
        sanitizer = DefaultHtmlMessageBodySanitizer(),
    )

    @Test
    fun `parseHtml should return empty paragraph when html is empty`() {
        // Arrange
        val html = ""

        // Act
        val result = testSubject.parseHtml(html)

        // Assert
        assertThat(result.sanitizedHtml).isEmpty()
        assertThat(result.containsUnsupportedComplexHtml).isFalse()
        assertThat(result.document).isEqualTo(RichTextDocument())
    }

    @Test
    fun `roundTrip should preserve all inline styles and nested or overlapping spans`() {
        // Arrange
        val text = "Hello bold italic link code"
        val document = RichTextDocument(
            blocks = listOf(
                RichTextBlock(
                    type = BlockType.Paragraph,
                    text = text,
                    spans = listOf(
                        InlineSpan(start = 0, end = 10, style = InlineStyle.Bold),
                        InlineSpan(start = 6, end = 17, style = InlineStyle.Italic),
                        InlineSpan(start = 11, end = 17, style = InlineStyle.Underline),
                        InlineSpan(start = 18, end = 22, style = InlineStyle.Link("https://example.com")),
                        InlineSpan(start = 23, end = 27, style = InlineStyle.InlineCode),
                        InlineSpan(start = 0, end = 5, style = InlineStyle.Strikethrough),
                    ),
                ),
            ),
        )

        // Act
        val html = testSubject.serializeToHtml(document)
        val parsed = testSubject.parseHtml(html)

        // Assert
        assertThat(parsed.containsUnsupportedComplexHtml).isFalse()
        assertThat(parsed.document.blocks).hasSize(1)
        assertThat(parsed.document.blocks.first().text).isEqualTo(text)
        assertThat(parsed.document.blocks.first().spans.toSet())
            .isEqualTo(document.blocks.first().spans.toSet())
    }

    @Test
    fun `roundTrip should group consecutive bullet and numbered list items`() {
        // Arrange
        val document = RichTextDocument(
            blocks = listOf(
                RichTextBlock(type = BlockType.BulletListItem, text = "One"),
                RichTextBlock(type = BlockType.BulletListItem, text = "Two"),
                RichTextBlock(type = BlockType.Paragraph, text = "Middle"),
                RichTextBlock(type = BlockType.NumberedListItem, text = "First"),
                RichTextBlock(type = BlockType.NumberedListItem, text = "Second"),
            ),
        )

        // Act
        val html = testSubject.serializeToHtml(document)
        val parsed = testSubject.parseHtml(html)

        // Assert
        assertThat(html).contains("<ul><li>One</li><li>Two</li></ul>")
        assertThat(html).contains("<ol><li>First</li><li>Second</li></ol>")
        assertThat(parsed.document).isEqualTo(document)
    }

    @Test
    fun `roundTrip should preserve headings blockquotes code blocks and empty lines`() {
        // Arrange
        val document = RichTextDocument(
            blocks = listOf(
                RichTextBlock(type = BlockType.Heading(level = 1), text = "Title"),
                RichTextBlock.emptyParagraph(),
                RichTextBlock(type = BlockType.Heading(level = 2), text = "Section"),
                RichTextBlock(type = BlockType.Heading(level = 3), text = "Subsection"),
                RichTextBlock(type = BlockType.Blockquote, text = "Quoted line 1\nQuoted line 2"),
                RichTextBlock(type = BlockType.CodeBlock, text = "fun main() {\n    println(\"hi\")\n}"),
            ),
        )

        // Act
        val html = testSubject.serializeToHtml(document)
        val parsed = testSubject.parseHtml(html)

        // Assert
        assertThat(html).contains("<p><br></p>")
        assertThat(html).contains("<blockquote>Quoted line 1<br>Quoted line 2</blockquote>")
        assertThat(html).contains("<pre><code>")
        assertThat(parsed.document).isEqualTo(document)
    }

    @Test
    fun `roundTrip should escape html script typed as plain text`() {
        // Arrange
        val plainText = "<script>alert('xss')</script> & <b>tag</b>"
        val document = RichTextDocument(
            blocks = listOf(
                RichTextBlock(type = BlockType.Paragraph, text = plainText),
            ),
        )

        // Act
        val html = testSubject.serializeToHtml(document)
        val parsed = testSubject.parseHtml(html)

        // Assert
        assertThat(html).contains("&lt;script&gt;alert('xss')&lt;/script&gt;")
        assertThat(html).doesNotContain("<script>")
        assertThat(parsed.document.blocks.first().text).isEqualTo(plainText)
    }

    @Test
    fun `parseHtml should clamp h4 to h6 headings to level 3`() {
        // Arrange
        // language=html
        val html = "<h4>H4</h4><h6>H6</h6>"

        // Act
        val result = testSubject.parseHtml(html)

        // Assert
        assertThat(result.document.blocks).containsExactly(
            RichTextBlock(type = BlockType.Heading(level = 3), text = "H4"),
            RichTextBlock(type = BlockType.Heading(level = 3), text = "H6"),
        )
    }

    @Test
    fun `parseHtml should parse external html tags and simple inline css styles`() {
        // Arrange
        // language=html
        val html = """<div><b>Bold</b> and <i>Italic</i></div>""" +
            """<p><span style="font-weight: 700; font-style: italic;">CSS</span> """ +
            """<span style="text-decoration: underline line-through;">Deco</span></p>"""

        // Act
        val result = testSubject.parseHtml(html)

        // Assert
        assertThat(result.containsUnsupportedComplexHtml).isFalse()
        assertThat(result.document.blocks).containsExactly(
            RichTextBlock(
                type = BlockType.Paragraph,
                text = "Bold and Italic",
                spans = listOf(
                    InlineSpan(start = 0, end = 4, style = InlineStyle.Bold),
                    InlineSpan(start = 9, end = 15, style = InlineStyle.Italic),
                ),
            ),
            RichTextBlock(
                type = BlockType.Paragraph,
                text = "CSS Deco",
                spans = listOf(
                    InlineSpan(start = 0, end = 3, style = InlineStyle.Bold),
                    InlineSpan(start = 0, end = 3, style = InlineStyle.Italic),
                    InlineSpan(start = 4, end = 8, style = InlineStyle.Underline),
                    InlineSpan(start = 4, end = 8, style = InlineStyle.Strikethrough),
                ),
            ),
        )
    }

    @Test
    fun `parseHtml should detect unsupported complex html for tables images hr and complex css`() {
        // Arrange & Act
        val tableResult = testSubject.parseHtml("<table><tr><td>Cell</td></tr></table>")
        val imageResult = testSubject.parseHtml("""<p>Hi <img src="https://example.com/a.png" alt="a"></p>""")
        val hrResult = testSubject.parseHtml("<p>Above</p><hr><p>Below</p>")
        val cssResult = testSubject.parseHtml("""<p><span style="color: red;">Colored</span></p>""")

        // Assert
        assertThat(tableResult.containsUnsupportedComplexHtml).isTrue()
        assertThat(imageResult.containsUnsupportedComplexHtml).isTrue()
        assertThat(hrResult.containsUnsupportedComplexHtml).isTrue()
        assertThat(cssResult.containsUnsupportedComplexHtml).isTrue()
    }

    @Test
    fun `htmlToPlainText should preserve line breaks lists and blockquotes`() {
        // Arrange
        // language=html
        val html = "<h1>Heading</h1><p>First<br>Second</p><ul><li>Bullet</li></ul>" +
            "<ol><li>One</li><li>Two</li></ol><blockquote>Quote A<br>Quote B</blockquote>"

        // Act
        val result = testSubject.htmlToPlainText(html)

        // Assert
        assertThat(result).isEqualTo(
            "Heading\nFirst\nSecond\n• Bullet\n1. One\n2. Two\n> Quote A\n> Quote B",
        )
    }

    @Test
    fun `parseHtml should collapse pretty-printed html newlines and indentation inside paragraphs`() {
        // Arrange
        // language=html
        val html = """
            <p>
                Hello
                <b>world</b>
                again
            </p>
        """.trimIndent()

        // Act
        val result = testSubject.parseHtml(html)

        // Assert
        assertThat(result.document.blocks).containsExactly(
            RichTextBlock(
                type = BlockType.Paragraph,
                text = "Hello world again",
                spans = listOf(InlineSpan(start = 6, end = 11, style = InlineStyle.Bold)),
            ),
        )
    }
}
