package net.thunderbird.feature.mail.message.composer.html

/**
 * Sanitizes user-authored or imported HTML message body content before rendering or sending.
 */
fun interface HtmlMessageBodySanitizer {
    /**
     * Sanitizes HTML message body content to strip active scripts, event handlers, and unsafe protocols.
     *
     * @param html Raw HTML message body fragment or document.
     * @return Safe HTML fragment suitable for rendering or outgoing MIME assembly.
     */
    fun sanitize(html: String): String
}
