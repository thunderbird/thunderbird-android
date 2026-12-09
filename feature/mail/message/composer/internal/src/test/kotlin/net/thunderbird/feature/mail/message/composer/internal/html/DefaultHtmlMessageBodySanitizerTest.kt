package net.thunderbird.feature.mail.message.composer.internal.html

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test

class DefaultHtmlMessageBodySanitizerTest {

    private val testSubject = DefaultHtmlMessageBodySanitizer()

    @Test
    fun `sanitize should return empty string when input is empty`() {
        // Arrange
        val input = ""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `sanitize should return input unchanged when input is plain text`() {
        // Arrange
        val input = "Just some plain message text"

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).isEqualTo("Just some plain message text")
    }

    @Test
    fun `sanitize should preserve rich formatting tags`() {
        // Arrange
        // language=html
        val input = "<h1>Title</h1><p><b>Bold</b> <strong>strong</strong> <i>italic</i> <em>em</em> " +
            "<u>underline</u> <s>strike</s> <del>deleted</del> <code>code</code></p>" +
            "<ul><li>Item 1</li></ul><ol><li>First</li></ol><blockquote>Quote</blockquote>" +
            "<pre><code>val x = 1</code></pre><hr>"

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("<h1>Title</h1>")
        assertThat(result).contains("<b>Bold</b>")
        assertThat(result).contains("<strong>strong</strong>")
        assertThat(result).contains("<i>italic</i>")
        assertThat(result).contains("<em>em</em>")
        assertThat(result).contains("<u>underline</u>")
        assertThat(result).contains("<s>strike</s>")
        assertThat(result).contains("<del>deleted</del>")
        assertThat(result).contains("<code>code</code>")
        assertThat(result).contains("<ul><li>Item 1</li></ul>")
        assertThat(result).contains("<ol><li>First</li></ol>")
        assertThat(result).contains("<blockquote>Quote</blockquote>")
        assertThat(result).contains("<pre><code>val x = 1</code></pre>")
        assertThat(result).contains("<hr>")
    }

    @Test
    fun `sanitize should preserve safe anchor protocols`() {
        // Arrange
        // language=html
        val input = """<p><a href="https://example.com">Web</a> """ +
            """<a href="http://example.com">Http</a> """ +
            """<a href="mailto:user@example.com">Mail</a> """ +
            """<a href="tel:+1234567890">Phone</a></p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("""href="https://example.com"""")
        assertThat(result).contains("""href="http://example.com"""")
        assertThat(result).contains("""href="mailto:user@example.com"""")
        assertThat(result).contains("""href="tel:+1234567890"""")
    }

    @Test
    fun `sanitize should remove unsafe anchor protocols`() {
        // Arrange
        // language=html
        val input = """<p><a href="javascript:alert(1)">JS</a> """ +
            """<a href="vbscript:msgbox(1)">VBS</a> """ +
            """<a href="file:///etc/passwd">File</a></p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).doesNotContain("javascript:")
        assertThat(result).doesNotContain("vbscript:")
        assertThat(result).doesNotContain("file:")
        assertThat(result).contains("<a>JS</a>")
    }

    @Test
    fun `sanitize should keep safe image sources and strip unsafe data uris`() {
        // Arrange
        // language=html
        val input = """<p><img src="https://example.com/a.png" alt="remote">""" +
            """<img src="cid:inline@example.com" alt="cid">""" +
            """<img src="data:image/png;base64,iVBORw0KGgo=" alt="png">""" +
            """<img src="data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==" alt="html">""" +
            """<img src="data:image/svg+xml;base64,PHN2Zy8+" alt="svg"></p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("""src="https://example.com/a.png"""")
        assertThat(result).contains("""src="cid:inline@example.com"""")
        assertThat(result).contains("""src="data:image/png;base64,iVBORw0KGgo="""")
        assertThat(result).doesNotContain("data:text/html")
        assertThat(result).doesNotContain("data:image/svg+xml")
    }

    @Test
    fun `sanitize should strip script style iframe object embed form input meta and link elements`() {
        // Arrange
        // language=html
        val input = "<p>Safe</p>" +
            "<script>alert('xss')</script>" +
            "<style>body { color: red; }</style>" +
            """<iframe src="https://evil.example"></iframe>""" +
            """<object data="https://evil.example/a"></object>""" +
            """<embed src="https://evil.example/b">""" +
            """<form action="https://evil.example"><input type="text" value="x"></form>""" +
            """<meta http-equiv="refresh" content="0;url=https://evil.example">""" +
            """<link rel="stylesheet" href="https://evil.example/a.css">"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).isEqualTo("<p>Safe</p>")
    }

    @Test
    fun `sanitize should strip inline event handler attributes`() {
        // Arrange
        // language=html
        val input = """<p onclick="alert(1)"><img src="https://example.com/a.png" onerror="alert(2)">""" +
            """<a href="https://example.com" onmouseover="alert(3)">Link</a></p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).doesNotContain("onclick")
        assertThat(result).doesNotContain("onerror")
        assertThat(result).doesNotContain("onmouseover")
        assertThat(result).doesNotContain("alert(")
        assertThat(result).contains("""href="https://example.com"""")
    }

    @Test
    fun `sanitize should strip dangerous css expressions while keeping safe inline styles`() {
        // Arrange
        // language=html
        val input = """<p style="color: red; background: url(javascript:alert(1)); width: expression(alert(2));">""" +
            """Styled</p><span style="font-weight: bold;">Bold</span>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("color: red;")
        assertThat(result).contains("""style="font-weight: bold;"""")
        assertThat(result).doesNotContain("javascript:")
        assertThat(result).doesNotContain("expression(")
        assertThat(result).doesNotContain("url(")
    }

    @Test
    fun `sanitize should keep valid png data uri even when base64 payload contains svg or script substrings`() {
        // Arrange
        val validPngWithSubstrings = "data:image/png;base64,iVBORw0KGgosvgAAscriptBB=="
        // language=html
        val input = """<p><img src="$validPngWithSubstrings" alt="inline"></p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("""src="$validPngWithSubstrings"""")
    }

    @Test
    fun `sanitize should strip css hex escapes and image-set remote fetch bypasses while keeping rgb colors`() {
        // Arrange
        // language=html
        val input = """<p style="color: rgb(12, 34, 56); background: \75 rl(https://tracker.invalid/x); """ +
            """background-image: image-set('https://tracker.invalid/y' 1x);">Text</p>"""

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).contains("color: rgb(12, 34, 56)")
        assertThat(result).doesNotContain("tracker.invalid")
        assertThat(result).doesNotContain("image-set")
    }

    @Test
    fun `sanitize should not leak text from title head noscript template textarea select or svg elements`() {
        // Arrange
        // language=html
        val input = "<html><head><title>HiddenTitle</title></head><body>" +
            "<p>Visible</p>" +
            "<noscript>HiddenNoscript</noscript>" +
            "<template>HiddenTemplate</template>" +
            "<textarea>HiddenTextarea</textarea>" +
            "<select><option>HiddenOption</option></select>" +
            "<button>HiddenButton</button>" +
            "<svg><text>HiddenSvg</text></svg>" +
            "</body></html>"

        // Act
        val result = testSubject.sanitize(input)

        // Assert
        assertThat(result).isEqualTo("<p>Visible</p>")
    }
}
