package net.zzr.thunderbird.translate.internal

/** Minimal JSON helpers that work in JVM unit tests (no Android org.json). */
internal object SimpleJson {
    fun escape(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    fun obj(vararg pairs: Pair<String, Any?>): String {
        val parts = pairs.mapNotNull { (k, v) ->
            when (v) {
                null -> null
                is Number, is Boolean -> "\"" + escape(k) + "\":" + v
                is String -> "\"" + escape(k) + "\":\"" + escape(v) + "\""
                else -> "\"" + escape(k) + "\":" + v.toString()
            }
        }
        return "{" + parts.joinToString(",") + "}"
    }

    fun arr(items: List<String>): String = "[" + items.joinToString(",") + "]"

    fun stringValue(json: String, key: String): String? {
        val patterns = listOf(
            Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""),
        )
        for (p in patterns) {
            val m = p.find(json) ?: continue
            return unescape(m.groupValues[1])
        }
        return null
    }

    fun intValue(json: String, key: String): Int? {
        val m = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(-?\\d+)").find(json) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    fun hasKey(json: String, key: String): Boolean =
        Regex("\"" + Regex.escape(key) + "\"\\s*:").containsMatchIn(json)

    fun firstObjectInArray(json: String, arrayKey: String): String? {
        val m = Regex("\"" + Regex.escape(arrayKey) + "\"\\s*:\\s*\\[\\s*(\\{[\\s\\S]*?\\})").find(json)
        return m?.groupValues?.get(1)
    }

    fun allObjectsInArray(json: String, arrayKey: String): List<String> {
        val m = Regex("\"" + Regex.escape(arrayKey) + "\"\\s*:\\s*\\[([\\s\\S]*?)\\]").find(json) ?: return emptyList()
        val body = m.groupValues[1]
        return Regex("\\{[\\s\\S]*?\\}").findAll(body).map { it.value }.toList()
    }

    /**
     * Decodes JSON string escapes in one left-to-right pass, so an escaped backslash is consumed
     * together with itself before the next character is looked at: the JSON text \\u6211 stays the
     * literal characters \u6211 and is not turned into Chinese.
     * Handles \" \\ \/ \b \f \n \r \t and \uXXXX (including surrogate pairs, which stay as a pair).
     * An invalid or truncated escape is kept as written.
     */
    private fun unescape(value: String): String {
        if (value.indexOf('\\') < 0) return value
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c != '\\' || i + 1 >= value.length) {
                sb.append(c)
                i++
                continue
            }
            when (value[i + 1]) {
                '"' -> { sb.append('"'); i += 2 }
                '\\' -> { sb.append('\\'); i += 2 }
                '/' -> { sb.append('/'); i += 2 }
                'b' -> { sb.append('\b'); i += 2 }
                'f' -> { sb.append('\u000C'); i += 2 }
                'n' -> { sb.append('\n'); i += 2 }
                'r' -> { sb.append('\r'); i += 2 }
                't' -> { sb.append('\t'); i += 2 }
                'u' -> {
                    val code = if (i + 6 <= value.length) hex4(value, i + 2) else -1
                    if (code >= 0) {
                        sb.append(code.toChar())
                        i += 6
                    } else {
                        sb.append(c)
                        i++
                    }
                }
                else -> {
                    // Not a JSON escape: keep the backslash and continue with the next character.
                    sb.append(c)
                    i++
                }
            }
        }
        return sb.toString()
    }

    private fun hex4(s: String, from: Int): Int {
        var v = 0
        for (k in from until from + 4) {
            val d = Character.digit(s[k], 16)
            if (d < 0) return -1
            v = v * 16 + d
        }
        return v
    }

    /** Value found at the top level of a JSON object. */
    sealed class Value {
        data class Str(val value: String) : Value()
        data class Obj(val json: String) : Value()
        object Other : Value()
    }

    /** Returns the top-level value for [key], or null if the key is absent or [json] is not an object. */
    fun topLevelValue(json: String, key: String): Value? {
        var i = skipWs(json, 0)
        if (i >= json.length || json[i] != '{') return null
        i++
        while (true) {
            i = skipWs(json, i)
            if (i >= json.length || json[i] == '}') return null
            if (json[i] != '"') return null
            val keyEnd = stringEnd(json, i) ?: return null
            val k = unescape(json.substring(i + 1, keyEnd))
            i = skipWs(json, keyEnd + 1)
            if (i >= json.length || json[i] != ':') return null
            i = skipWs(json, i + 1)
            if (i >= json.length) return null
            val valueEnd = valueEnd(json, i) ?: return null
            if (k == key) {
                return when (json[i]) {
                    '"' -> {
                        val end = stringEnd(json, i) ?: return null
                        Value.Str(unescape(json.substring(i + 1, end)))
                    }
                    '{' -> Value.Obj(json.substring(i, valueEnd))
                    else -> Value.Other
                }
            }
            i = skipWs(json, valueEnd)
            if (i < json.length && json[i] == ',') {
                i++
                continue
            }
            return null
        }
    }

    fun topLevelString(json: String, key: String): String? =
        (topLevelValue(json, key) as? Value.Str)?.value

    fun topLevelObject(json: String, key: String): String? =
        (topLevelValue(json, key) as? Value.Obj)?.json

    private fun skipWs(s: String, from: Int): Int {
        var i = from
        while (i < s.length && s[i].isWhitespace()) i++
        return i
    }

    /** [start] points at the opening quote. Returns index of the closing quote. */
    private fun stringEnd(s: String, start: Int): Int? {
        var i = start + 1
        while (i < s.length) {
            when (s[i]) {
                '\\' -> i += 2
                '"' -> return i
                else -> i++
            }
        }
        return null
    }

    /** Returns index just after the JSON value starting at [start]. */
    private fun valueEnd(s: String, start: Int): Int? {
        if (start >= s.length) return null
        when (s[start]) {
            '"' -> return stringEnd(s, start)?.plus(1)
            '{', '[' -> {
                var depth = 0
                var i = start
                while (i < s.length) {
                    when (s[i]) {
                        '"' -> {
                            val end = stringEnd(s, i) ?: return null
                            i = end + 1
                            continue
                        }
                        '{', '[' -> depth++
                        '}', ']' -> {
                            depth--
                            if (depth == 0) return i + 1
                        }
                    }
                    i++
                }
                return null
            }
            else -> {
                var i = start
                while (i < s.length && s[i] != ',' && s[i] != '}' && s[i] != ']' && !s[i].isWhitespace()) i++
                return i
            }
        }
    }
}
