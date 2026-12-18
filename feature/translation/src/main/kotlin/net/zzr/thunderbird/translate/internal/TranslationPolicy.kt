package net.zzr.thunderbird.translate.internal

object TranslationPolicy {
    const val MAX_CHARS = 20_000
    const val CONNECT_TIMEOUT_MS = 15_000L
    const val READ_TIMEOUT_MS = 45_000L

    fun enforceLength(content: String): String {
        if (content.length <= MAX_CHARS) return content
        return content.take(MAX_CHARS)
    }
}
