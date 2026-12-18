package net.zzr.thunderbird.translate.settings

import android.content.Context
import android.content.SharedPreferences
import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.PrimaryEngineChoice
import org.json.JSONArray
import org.json.JSONObject

class TranslationSettingsStore(
    context: Context,
    private val secretBox: SecretBox = KeystoreSecretBox(),
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE)

    fun getPrimaryEngineChoice(): PrimaryEngineChoice? = when (prefs.getString(KEY_PRIMARY, null)) {
        "GOOGLE" -> PrimaryEngineChoice.GOOGLE
        "BAIDU" -> PrimaryEngineChoice.BAIDU
        else -> null
    }

    fun setPrimaryEngineChoice(choice: PrimaryEngineChoice?) {
        prefs.edit().putString(KEY_PRIMARY, choice?.name).apply()
    }

    fun getFallbackEngineId(): String? = prefs.getString(KEY_FALLBACK_ID, null)

    fun setFallbackEngineId(id: String?) {
        prefs.edit().putString(KEY_FALLBACK_ID, id).apply()
    }

    fun privacyAccepted(engineId: String): Boolean = prefs.getBoolean(privacyKey(engineId), false)

    fun acceptPrivacy(engineId: String) {
        prefs.edit().putBoolean(privacyKey(engineId), true).apply()
    }

    fun revokePrivacy(engineId: String) {
        prefs.edit().remove(privacyKey(engineId)).apply()
    }

    /**
     * Reads configs. Secrets are stored encrypted with an Android Keystore key.
     * Legacy plaintext secrets are migrated to encrypted form on first read.
     */
    @Synchronized
    fun listConfigs(): List<StoredEngine> {
        val raw = prefs.getString(KEY_ENGINES, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = ArrayList<StoredEngine>(arr.length())
        var needsRewrite = false
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            val apiKey = readSecret(o, "apiKey")
            val appId = readSecret(o, "appId")
            val appSecret = readSecret(o, "appSecret")
            if (apiKey.legacyPlaintext || appId.legacyPlaintext || appSecret.legacyPlaintext) needsRewrite = true
            val unreadable = buildSet {
                if (apiKey.unreadable) add("apiKey")
                if (appId.unreadable) add("appId")
                if (appSecret.unreadable) add("appSecret")
            }
            out += StoredEngine(
                id = id,
                kind = EngineKind.valueOf(o.getString("kind")),
                displayName = o.getString("displayName"),
                endpoint = o.optString("endpoint").ifBlank { null },
                model = o.optString("model").ifBlank { null },
                apiKey = apiKey.value,
                appId = appId.value,
                appSecret = appSecret.value,
                unreadableSecrets = unreadable,
                rawSecrets = mapOf("apiKey" to apiKey.raw, "appId" to appId.raw, "appSecret" to appSecret.raw),
            )
        }
        if (needsRewrite) {
            // Rewrite so no plaintext secret stays on disk. If encryption is unavailable,
            // drop the plaintext secrets instead of keeping them unencrypted.
            if (!writeConfigs(out)) {
                val stripped = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    for (field in SECRET_FIELDS) {
                        val v = o.optString(field)
                        if (v.isNotBlank() && !KeystoreSecretBox.isEncrypted(v)) o.put(field, "")
                    }
                    stripped.put(o)
                }
                prefs.edit().putString(KEY_ENGINES, stripped.toString()).commit()
            }
        }
        return out
    }

    /**
     * [value] is the decrypted secret (null when absent or unreadable).
     * [raw] is exactly what is on disk for this field ("" when absent), so a ciphertext that cannot
     * be decrypted can still be preserved instead of being dropped.
     */
    private class SecretRead(val value: String?, val legacyPlaintext: Boolean, val raw: String) {
        val unreadable: Boolean get() = value == null && raw.isNotBlank()
    }

    private fun readSecret(o: JSONObject, field: String): SecretRead {
        val stored = o.optString(field)
        if (stored.isBlank()) return SecretRead(null, false, "")
        if (KeystoreSecretBox.isEncrypted(stored)) {
            return SecretRead(secretBox.decrypt(stored)?.ifBlank { null }, false, stored)
        }
        return SecretRead(stored, true, stored)
    }

    @Synchronized
    fun saveConfigs(configs: List<StoredEngine>) {
        if (!writeConfigs(configs)) {
            throw IllegalStateException("无法使用 Android Keystore 加密保存密钥，已取消保存")
        }
    }

    /** Returns false when a secret could not be encrypted; nothing is written in that case. */
    private fun writeConfigs(configs: List<StoredEngine>): Boolean {
        val onDisk = diskSecrets()
        val arr = JSONArray()
        try {
            configs.forEach { c ->
                // What is on disk now for this engine id wins over the snapshot carried by [c],
                // because another write may have happened since [c] was read.
                val disk = onDisk[c.id] ?: c.rawSecrets
                arr.put(
                    JSONObject()
                        .put("id", c.id)
                        .put("kind", c.kind.name)
                        .put("displayName", c.displayName)
                        .put("endpoint", c.endpoint ?: "")
                        .put("model", c.model ?: "")
                        .put("apiKey", secretForWrite(c, "apiKey", c.apiKey, disk, clearWhenBlank = "apiKey" in c.clearedSecrets))
                        .put("appId", secretForWrite(c, "appId", c.appId, disk, clearWhenBlank = false))
                        .put("appSecret", secretForWrite(c, "appSecret", c.appSecret, disk, clearWhenBlank = "appSecret" in c.clearedSecrets)),
                )
            }
        } catch (e: Exception) {
            return false
        }
        prefs.edit().putString(KEY_ENGINES, arr.toString()).commit()
        return true
    }

    /**
     * Value to store for one secret field.
     * - A non-blank [value] is a new secret and is encrypted.
     * - A blank [value] keeps what is already on disk, unless the user explicitly asked to clear it.
     *   Keeping uses the stored text itself, so a ciphertext that cannot be decrypted is preserved
     *   byte for byte instead of being replaced by "".
     * - appId is shown in the editor, so for Baidu a blank appId means the user emptied it; it is
     *   only kept when the stored appId could not be decrypted (the editor then showed nothing).
     */
    private fun secretForWrite(
        c: StoredEngine,
        field: String,
        value: String?,
        disk: Map<String, String>,
        clearWhenBlank: Boolean,
    ): String {
        if (!value.isNullOrBlank()) return secretBox.encrypt(value)
        if (clearWhenBlank) return ""
        val stored = disk[field].orEmpty()
        if (stored.isBlank()) return ""
        if (KeystoreSecretBox.isEncrypted(stored)) {
            if (field == "appId" && c.kind == EngineKind.BAIDU && secretBox.decrypt(stored) != null) return ""
            return stored
        }
        // Legacy plaintext still on disk (normally migrated on read). It was readable, so a blank
        // Baidu appId means the user emptied the field.
        if (field == "appId" && c.kind == EngineKind.BAIDU) return ""
        // Otherwise encrypt it rather than keep it in the clear.
        return secretBox.encrypt(stored)
    }

    /** Raw stored secret fields per engine id, read straight from preferences without decrypting. */
    private fun diskSecrets(): Map<String, Map<String, String>> {
        val raw = prefs.getString(KEY_ENGINES, "[]") ?: "[]"
        val out = HashMap<String, Map<String, String>>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank() || out.containsKey(id)) continue
                out[id] = SECRET_FIELDS.associateWith { o.optString(it) }
            }
        } catch (e: Exception) {
            return emptyMap()
        }
        return out
    }

    fun upsert(config: StoredEngine) {
        val list = listConfigs().toMutableList()
        val idx = list.indexOfFirst { it.id == config.id }
        if (idx >= 0) list[idx] = config else list += config
        saveConfigs(list)
    }

    fun delete(id: String) {
        saveConfigs(listConfigs().filterNot { it.id == id })
        if (getFallbackEngineId() == id) setFallbackEngineId(null)
    }

    fun ensureDefaults() {
        if (listConfigs().isNotEmpty()) return
        saveConfigs(
            listOf(
                StoredEngine(
                    id = "google-default",
                    kind = EngineKind.GOOGLE,
                    displayName = "Google Cloud Translation",
                    endpoint = "https://translation.googleapis.com/language/translate/v2",
                ),
                StoredEngine(
                    id = "baidu-default",
                    kind = EngineKind.BAIDU,
                    displayName = "百度翻译",
                    endpoint = "https://fanyi-api.baidu.com/api/trans/vip/translate",
                ),
                StoredEngine(
                    id = "openai-compatible-default",
                    kind = EngineKind.OPENAI_COMPATIBLE,
                    displayName = "OpenAI 兼容接口",
                    endpoint = "https://api.openai.com/v1/chat/completions",
                    model = "gpt-4o-mini",
                ),
            ),
        )
    }

    fun toPublic(config: StoredEngine): EngineConfig = EngineConfig(
        id = config.id,
        kind = config.kind,
        displayName = config.displayName,
        endpoint = config.endpoint,
        model = config.model,
        apiKeyConfigured = !config.apiKey.isNullOrBlank() || config.hasStoredSecret("apiKey") ||
            (
                (!config.appId.isNullOrBlank() || config.hasStoredSecret("appId")) &&
                    (!config.appSecret.isNullOrBlank() || config.hasStoredSecret("appSecret"))
                ),
    )

    data class StoredEngine(
        val id: String,
        val kind: EngineKind,
        val displayName: String,
        val endpoint: String? = null,
        val model: String? = null,
        val apiKey: String? = null,
        val appId: String? = null,
        val appSecret: String? = null,
        /**
         * Secret fields ("apiKey", "appId", "appSecret") that are stored on disk but could not be
         * decrypted. The secret is still saved; only reading it failed. Never contains the secret.
         */
        val unreadableSecrets: Set<String> = emptySet(),
        /** Raw stored text per secret field as read from disk. Used only to preserve it on rewrite. */
        internal val rawSecrets: Map<String, String> = emptyMap(),
        /**
         * Secret fields the user explicitly asked to clear. Only these may turn a stored secret
         * into "". A blank apiKey/appSecret without this flag keeps the stored value.
         */
        val clearedSecrets: Set<String> = emptySet(),
    ) {
        /** True when a secret is stored for this engine, even if it currently cannot be decrypted. */
        fun hasStoredSecret(field: String): Boolean =
            !(rawSecrets[field].isNullOrBlank()) || field in unreadableSecrets
    }

    private fun privacyKey(engineId: String) = "privacy_$engineId"

    companion object {
        private const val KEY_PRIMARY = "primary_engine"
        private const val KEY_FALLBACK_ID = "fallback_engine_id"
        private const val KEY_ENGINES = "engines_json"
        private val SECRET_FIELDS = listOf("apiKey", "appId", "appSecret")
    }
}
