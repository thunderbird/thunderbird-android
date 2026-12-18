package net.zzr.thunderbird.translate.internal

import net.zzr.thunderbird.translate.api.TranslationResult
import java.security.MessageDigest

class TranslationCache(private val maxEntries: Int = 64) {
    private data class Key(val contentHash: String, val engineId: String, val target: String)
    private val map = object : LinkedHashMap<Key, TranslationResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, TranslationResult>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(content: String, engineId: String, target: String): TranslationResult? {
        return map[Key(hash(content), engineId, target)]?.copy(cached = true)
    }

    @Synchronized
    fun put(content: String, engineId: String, target: String, result: TranslationResult) {
        map[Key(hash(content), engineId, target)] = result.copy(cached = false)
    }

    @Synchronized
    fun clear() = map.clear()

    companion object {
        fun hash(content: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
