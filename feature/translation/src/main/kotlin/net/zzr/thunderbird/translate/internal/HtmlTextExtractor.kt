package net.zzr.thunderbird.translate.internal

object HtmlTextExtractor {
    fun toPlainText(htmlOrText: String?): String {
        if (htmlOrText.isNullOrBlank()) return ""
        var s = htmlOrText
        s = Regex("(?is)<(script|style)[^>]*>.*?</\\1>").replace(s, " ")
        s = Regex("(?i)<br\\s*/?>").replace(s, "\n")
        s = Regex("(?i)</(p|div|li|h[1-6]|tr)>").replace(s, "\n")
        s = Regex("(?s)<[^>]+>").replace(s, "")
        s = Regex("&([a-zA-Z]+);").replace(s) { m ->
            when (m.groupValues[1].lowercase()) {
                "nbsp" -> " "
                "lt" -> "<"
                "gt" -> ">"
                "amp" -> "&"
                "quot" -> "\""
                "apos" -> "'"
                else -> m.value
            }
        }
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        return Regex("[\\t\\x0B\\f\\r ]+").replace(s, " ").trim()
    }
}
