package net.thunderbird.feature.mail.message.composer.internal.html

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.safety.Cleaner
import com.fleeksoft.ksoup.safety.Safelist
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer

/**
 * Sanitizes HTML message bodies using a Ksoup [Safelist.relaxed] baseline with strict
 * data-image MIME checks, discarded-element stripping, and an inline CSS property allowlist.
 */
internal class DefaultHtmlMessageBodySanitizer : HtmlMessageBodySanitizer {

    private val safelist: Safelist = Safelist.relaxed()
        .addTags("s", "del", "ins", "hr")
        .addAttributes(":all", "style", "class", "dir", "align")
        .removeProtocols("a", "href", "ftp")
        .addProtocols("a", "href", "http", "https", "mailto", "tel")
        .addProtocols("img", "src", "http", "https", "cid", "data")

    override fun sanitize(html: String): String {
        if (html.isEmpty()) {
            return ""
        }

        // Parse as a full document so <head>/<title> nodes are routed to head() rather than leaking into body().
        val dirtyDocument = Ksoup.parse(html)
        dirtyDocument.head().remove()
        dirtyDocument.select(FORBIDDEN_ELEMENTS_SELECTOR).remove()

        val cleanDocument = Cleaner(safelist).clean(dirtyDocument)
        cleanDocument.outputSettings().prettyPrint(false)

        sanitizeImageSources(cleanDocument)
        sanitizeInlineStyles(cleanDocument)

        return cleanDocument.body().html()
    }

    private fun sanitizeImageSources(document: Document) {
        for (image in document.select("img[src]")) {
            val src = image.attr("src").trim()
            if (src.startsWith(DATA_SCHEME_PREFIX, ignoreCase = true) && !isSafeDataImageUri(src)) {
                image.removeAttr("src")
            }
        }
    }

    private fun isSafeDataImageUri(uri: String): Boolean {
        val commaIndex = uri.indexOf(',')
        if (commaIndex <= 0) {
            return false
        }
        val header = uri.substring(0, commaIndex).trim().lowercase()
        val payload = uri.substring(commaIndex + 1).trim()
        return SAFE_DATA_IMAGE_HEADER_REGEX.matches(header) &&
            payload.isNotEmpty() &&
            BASE64_PAYLOAD_REGEX.matches(payload)
    }

    private fun sanitizeInlineStyles(document: Document) {
        for (element in document.select("[style]")) {
            val rawStyle = element.attr("style")
            val withoutComments = CSS_COMMENT_REGEX.replace(rawStyle, "")
            val safeDeclarations = withoutComments.split(';')
                .map { declaration -> declaration.trim() }
                .filter { declaration -> isSafeCssDeclaration(declaration) }
            if (safeDeclarations.isEmpty()) {
                element.removeAttr("style")
            } else if (safeDeclarations.size != rawStyle.split(';').count { it.isNotBlank() } ||
                rawStyle.contains("/*") ||
                rawStyle.contains('\\')
            ) {
                element.attr("style", safeDeclarations.joinToString(separator = "; ") + ";")
            }
        }
    }

    private fun isSafeCssDeclaration(declaration: String): Boolean {
        val colonIndex = declaration.indexOf(':')
        val hasSafeSyntax = declaration.isNotEmpty() &&
            colonIndex > 0 &&
            !declaration.contains('\\') &&
            !CONTROL_CHAR_REGEX.containsMatchIn(declaration)
        if (!hasSafeSyntax) {
            return false
        }
        val property = declaration.substring(0, colonIndex).trim().lowercase()
        val value = declaration.substring(colonIndex + 1).trim()
        return property in ALLOWED_CSS_PROPERTIES &&
            value.isNotEmpty() &&
            !FORBIDDEN_VALUE_CHARS_REGEX.containsMatchIn(value) &&
            areAllCssFunctionsAllowedColorLiterals(value)
    }

    private fun areAllCssFunctionsAllowedColorLiterals(value: String): Boolean {
        val openCount = value.count { it == '(' }
        val closeCount = value.count { it == ')' }
        val matches = CSS_FUNCTION_CALL_REGEX.findAll(value).toList()
        return openCount == closeCount &&
            matches.size == openCount &&
            matches.all { match -> SAFE_CSS_COLOR_FUNCTION_REGEX.matches(match.value) }
    }

    private companion object {
        private const val FORBIDDEN_ELEMENTS_SELECTOR =
            "head, title, script, style, noscript, template, iframe, object, embed, " +
                "form, input, textarea, select, option, button, svg, math, meta, link"
        private const val DATA_SCHEME_PREFIX = "data:"
        private val SAFE_DATA_IMAGE_HEADER_REGEX =
            Regex("^data:image/(?:png|jpe?g|gif|webp|bmp);base64$")
        private val BASE64_PAYLOAD_REGEX = Regex("^[A-Za-z0-9+/=\\s]+$")
        private val CSS_COMMENT_REGEX = Regex("/\\*.*?\\*/", setOf(RegexOption.DOT_MATCHES_ALL))
        private val CONTROL_CHAR_REGEX = Regex("[\\u0000-\\u001F\\u007F]")
        private val FORBIDDEN_VALUE_CHARS_REGEX = Regex("[;{}<>@\"']")
        private val CSS_FUNCTION_CALL_REGEX = Regex("[A-Za-z0-9_-]*\\([^()]*\\)")
        private val SAFE_CSS_COLOR_FUNCTION_REGEX =
            Regex("^(?:rgb|rgba|hsl|hsla)\\([0-9.,%\\s/]+\\)$", RegexOption.IGNORE_CASE)
        private val ALLOWED_CSS_PROPERTIES = setOf(
            "color",
            "background-color",
            "font-weight",
            "font-style",
            "font-size",
            "font-family",
            "text-decoration",
            "text-decoration-line",
            "text-align",
            "line-height",
            "margin",
            "margin-top",
            "margin-right",
            "margin-bottom",
            "margin-left",
            "padding",
            "padding-top",
            "padding-right",
            "padding-bottom",
            "padding-left",
            "border",
            "border-top",
            "border-right",
            "border-bottom",
            "border-left",
            "border-color",
            "border-width",
            "border-style",
            "border-collapse",
            "width",
            "max-width",
            "height",
        )
    }
}
