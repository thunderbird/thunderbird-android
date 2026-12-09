package net.thunderbird.feature.mail.message.composer.internal.html

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.safety.Cleaner
import com.fleeksoft.ksoup.safety.Safelist
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer

/**
 * Sanitizes HTML message bodies using a Ksoup [Safelist.relaxed] baseline with tightened
 * URI protocol and inline CSS checks.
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

        val dirtyDocument = Ksoup.parseBodyFragment(html)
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
        val normalized = uri.trim().lowercase()
        val hasSafePrefix = SAFE_DATA_IMAGE_REGEX.matches(normalized)
        val containsBlockedContent = normalized.contains("svg") ||
            normalized.contains("script") ||
            normalized.contains("javascript:")
        return hasSafePrefix && !containsBlockedContent
    }

    private fun sanitizeInlineStyles(document: Document) {
        for (element in document.select("[style]")) {
            val rawStyle = element.attr("style")
            if (UNSAFE_CSS_REGEX.containsMatchIn(normalizeCssForInspection(rawStyle))) {
                val safeDeclarations = rawStyle.split(';')
                    .map { declaration -> declaration.trim() }
                    .filter { declaration ->
                        declaration.isNotEmpty() &&
                            !UNSAFE_CSS_REGEX.containsMatchIn(normalizeCssForInspection(declaration))
                    }
                if (safeDeclarations.isEmpty()) {
                    element.removeAttr("style")
                } else {
                    element.attr("style", safeDeclarations.joinToString(separator = "; ") + ";")
                }
            }
        }
    }

    private fun normalizeCssForInspection(css: String): String {
        val withoutComments = CSS_COMMENT_REGEX.replace(css, "")
        val withoutBackslashes = withoutComments.replace("\\", "")
        return WHITESPACE_AND_CONTROL_REGEX.replace(withoutBackslashes, "").lowercase()
    }

    private companion object {
        private const val FORBIDDEN_ELEMENTS_SELECTOR =
            "script, style, iframe, object, embed, form, input, meta, link"
        private const val DATA_SCHEME_PREFIX = "data:"
        private val SAFE_DATA_IMAGE_REGEX = Regex("^data:image/[a-z0-9.+-]+;base64,[a-z0-9+/=\\s]+$")
        private val CSS_COMMENT_REGEX = Regex("/\\*.*?\\*/", setOf(RegexOption.DOT_MATCHES_ALL))
        private val WHITESPACE_AND_CONTROL_REGEX = Regex("[\\s\\u0000-\\u001F]+")
        private val UNSAFE_CSS_REGEX =
            Regex("javascript:|vbscript:|data:|expression\\(|url\\(|@import|-moz-binding|behavior:")
    }
}
