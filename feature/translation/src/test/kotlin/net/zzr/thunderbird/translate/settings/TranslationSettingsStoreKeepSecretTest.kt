package net.zzr.thunderbird.translate.settings

import android.content.Context
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Secret box whose decryption can be switched off to simulate a ciphertext that cannot be read. */
private class SwitchableSecretBox(private val inner: SecretBox = FakeSecretBox()) : SecretBox {
    var decryptFails = false
    override fun encrypt(plain: String): String = inner.encrypt(plain)
    override fun decrypt(stored: String): String? = if (decryptFails) null else inner.decrypt(stored)
}

@RunWith(RobolectricTestRunner::class)
class TranslationSettingsStoreKeepSecretTest {
    private lateinit var context: Context
    private lateinit var box: SwitchableSecretBox

    private fun rawPrefs(): String =
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).getString("engines_json", "") ?: ""

    private fun store() = TranslationSettingsStore(context, box)

    private fun storedCipher(id: String, field: String): String {
        val arr = org.json.JSONArray(rawPrefs())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getString("id") == id) return o.optString(field)
        }
        return ""
    }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        box = SwitchableSecretBox()
    }

    private fun seedDeepSeek() {
        store().saveConfigs(
            listOf(
                StoredEngine("google-default", EngineKind.GOOGLE, "Google"),
                StoredEngine("baidu-default", EngineKind.BAIDU, "百度", appId = "fake-app-id", appSecret = "fake-baidu-secret"),
                StoredEngine(
                    "deepseek",
                    EngineKind.OPENAI_COMPATIBLE,
                    "DeepSeek",
                    endpoint = "https://api.deepseek.com/v1/chat/completions",
                    model = "deepseek-chat",
                    apiKey = "fake-deepseek-key",
                ),
            ),
        )
    }

    @Test
    fun savedKeySurvivesReopenLeaveAndRepeatedSaves() {
        seedDeepSeek()
        val cipher = storedCipher("deepseek", "apiKey")
        assertTrue(cipher.startsWith("ks1:"))
        // Reopen the settings page several times (new store instance each time), like leaving and coming back.
        repeat(3) {
            val s = store()
            val deepseek = s.listConfigs().first { it.id == "deepseek" }
            assertEquals("fake-deepseek-key", deepseek.apiKey)
            // Editor save with blank key field: blank means keep.
            s.upsert(deepseek.copy(apiKey = deepseek.apiKey, displayName = "DeepSeek"))
        }
        assertEquals("fake-deepseek-key", store().listConfigs().first { it.id == "deepseek" }.apiKey)
    }

    @Test
    fun unreadableKeyIsReportedAsStoredNotAsMissing() {
        seedDeepSeek()
        box.decryptFails = true
        val deepseek = store().listConfigs().first { it.id == "deepseek" }
        assertNull(deepseek.apiKey)
        assertTrue("apiKey" in deepseek.unreadableSecrets)
        assertTrue(deepseek.hasStoredSecret("apiKey"))
        assertTrue(store().toPublic(deepseek).apiKeyConfigured)
    }

    @Test
    fun unreadableKeyIsKeptWhenSavingAgainWithBlankField() {
        seedDeepSeek()
        val cipher = storedCipher("deepseek", "apiKey")
        box.decryptFails = true
        val s = store()
        val deepseek = s.listConfigs().first { it.id == "deepseek" }
        // What the editor sends when the key field is left blank: apiKey = initial.apiKey = null.
        s.upsert(deepseek.copy(apiKey = null, model = "deepseek-reasoner"))
        assertEquals(cipher, storedCipher("deepseek", "apiKey"))
        box.decryptFails = false
        val again = store().listConfigs().first { it.id == "deepseek" }
        assertEquals("fake-deepseek-key", again.apiKey)
        assertEquals("deepseek-reasoner", again.model)
    }

    @Test
    fun unreadableKeysAreKeptWhenAddingAnotherEngine() {
        seedDeepSeek()
        val ds = storedCipher("deepseek", "apiKey")
        val baiduId = storedCipher("baidu-default", "appId")
        val baiduSecret = storedCipher("baidu-default", "appSecret")
        box.decryptFails = true
        // "Add OpenAI compatible" / "add custom" creates an engine through upsert, which rewrites the whole list.
        store().upsert(StoredEngine("custom-1", EngineKind.CUSTOM, "自定义 API 1"))
        store().upsert(StoredEngine("openai-2", EngineKind.OPENAI_COMPATIBLE, "OpenAI 兼容接口 2"))
        store().delete("custom-1")
        assertEquals(ds, storedCipher("deepseek", "apiKey"))
        assertEquals(baiduId, storedCipher("baidu-default", "appId"))
        assertEquals(baiduSecret, storedCipher("baidu-default", "appSecret"))
        box.decryptFails = false
        val loaded = store().listConfigs()
        assertEquals("fake-deepseek-key", loaded.first { it.id == "deepseek" }.apiKey)
        assertEquals("fake-app-id", loaded.first { it.id == "baidu-default" }.appId)
        assertEquals("fake-baidu-secret", loaded.first { it.id == "baidu-default" }.appSecret)
    }

    @Test
    fun unreadableKeysAreKeptBySaveConfigsFromStaleList() {
        seedDeepSeek()
        val ds = storedCipher("deepseek", "apiKey")
        val stale = store().listConfigs()
        box.decryptFails = true
        val unreadableList = store().listConfigs()
        store().saveConfigs(unreadableList)
        assertEquals(ds, storedCipher("deepseek", "apiKey"))
        // A list read before, whose objects carry no raw snapshot, must also not wipe the stored ciphertext.
        val noSnapshot = stale.map { it.copy(apiKey = null, appId = null, appSecret = null, rawSecrets = emptyMap()) }
        store().saveConfigs(noSnapshot)
        assertEquals(ds, storedCipher("deepseek", "apiKey"))
    }

    @Test
    fun explicitClearRemovesKeyAndNewValueReplacesIt() {
        seedDeepSeek()
        val s = store()
        val deepseek = s.listConfigs().first { it.id == "deepseek" }
        s.upsert(deepseek.copy(apiKey = "fake-new-key"))
        assertEquals("fake-new-key", store().listConfigs().first { it.id == "deepseek" }.apiKey)
        val updated = store().listConfigs().first { it.id == "deepseek" }
        s.upsert(updated.copy(apiKey = null, clearedSecrets = setOf("apiKey", "appSecret")))
        assertEquals("", storedCipher("deepseek", "apiKey"))
        assertNull(store().listConfigs().first { it.id == "deepseek" }.apiKey)
    }

    @Test
    fun explicitClearWorksEvenWhenStoredKeyIsUnreadable() {
        seedDeepSeek()
        box.decryptFails = true
        val s = store()
        val deepseek = s.listConfigs().first { it.id == "deepseek" }
        s.upsert(deepseek.copy(apiKey = null, clearedSecrets = setOf("apiKey", "appSecret")))
        assertEquals("", storedCipher("deepseek", "apiKey"))
    }

    @Test
    fun baiduAppIdClearedByUserIsRemovedButUnreadableAppIdIsKept() {
        seedDeepSeek()
        val s = store()
        val baidu = s.listConfigs().first { it.id == "baidu-default" }
        s.upsert(baidu.copy(appId = null))
        assertEquals("", storedCipher("baidu-default", "appId"))
        assertEquals("fake-baidu-secret", store().listConfigs().first { it.id == "baidu-default" }.appSecret)

        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        seedDeepSeek()
        val cipher = storedCipher("baidu-default", "appId")
        box.decryptFails = true
        val s2 = store()
        val unreadable = s2.listConfigs().first { it.id == "baidu-default" }
        assertTrue("appId" in unreadable.unreadableSecrets)
        s2.upsert(unreadable.copy(appId = null))
        assertEquals(cipher, storedCipher("baidu-default", "appId"))
    }

    @Test
    fun unreadableCiphertextIsNotDroppedByLegacyMigrationOfAnotherEngine() {
        seedDeepSeek()
        val ds = storedCipher("deepseek", "apiKey")
        // Turn the Google key into legacy plaintext so that listConfigs runs the migration rewrite,
        // while the DeepSeek ciphertext cannot be decrypted.
        val readable = FakeSecretBox()
        val prefs = context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE)
        val arr = org.json.JSONArray(rawPrefs())
        arr.getJSONObject(0).put("apiKey", "legacy-google-plain")
        prefs.edit().putString("engines_json", arr.toString()).commit()
        box.decryptFails = true
        store().listConfigs()
        assertEquals(ds, storedCipher("deepseek", "apiKey"))
        assertFalse(rawPrefs().contains("legacy-google-plain"))
        assertTrue(storedCipher("google-default", "apiKey").startsWith("ks1:"))
        assertEquals("legacy-google-plain", readable.decrypt(storedCipher("google-default", "apiKey")))
    }
}
