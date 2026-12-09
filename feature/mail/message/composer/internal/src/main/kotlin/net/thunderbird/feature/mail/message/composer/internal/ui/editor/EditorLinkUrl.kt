package net.thunderbird.feature.mail.message.composer.internal.ui.editor

private val webPrefixes = listOf("http://", "https://")
private val otherSchemePrefixes = listOf("mailto:", "tel:")
private val bareDomain = Regex("""^[\p{L}\p{N}-]+(\.[\p{L}\p{N}-]+)+(:\d{1,5})?([/?#].*)?$""")

/**
 * Validates a link entered by the user. Only `http`, `https`, `mailto` and `tel` links are allowed, and `https://` is
 * added to bare domains.
 *
 * @return The link to use, or `null` when the input isn't an acceptable link.
 */
internal fun normalizeLinkUrl(input: String): String? {
    val url = input.trim()
    val webPrefix = webPrefixes.firstOrNull { url.startsWith(it, ignoreCase = true) }
    val otherPrefix = otherSchemePrefixes.firstOrNull { url.startsWith(it, ignoreCase = true) }

    return when {
        url.any { it.isWhitespace() || it.isISOControl() } -> null
        webPrefix != null -> url.takeIf { it.length > webPrefix.length && it[webPrefix.length] != '/' }
        otherPrefix != null -> url.takeIf { it.length > otherPrefix.length }
        bareDomain.matches(url) -> "https://$url"
        else -> null
    }
}
