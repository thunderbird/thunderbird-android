package net.zzr.thunderbird.translate.settings

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine

@RunWith(RobolectricTestRunner::class)
class TranslationSettingsStoreEncryptionTest {
    private lateinit var context: Context

    private fun rawPrefs(): String =
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).getString("engines_json", "") ?: ""

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun secretsAreNotStoredInPlaintext() {
        val store = TranslationSettingsStore(context, FakeSecretBox())
        store.saveConfigs(
            listOf(
                StoredEngine("g", EngineKind.GOOGLE, "G", apiKey = "fake-google-secret-123"),
                StoredEngine("b", EngineKind.BAIDU, "B", appId = "fake-app-id-456", appSecret = "fake-baidu-secret-789"),
            ),
        )
        val raw = rawPrefs()
        assertFalse(raw.contains("fake-google-secret-123"))
        assertFalse(raw.contains("fake-app-id-456"))
        assertFalse(raw.contains("fake-baidu-secret-789"))
        assertTrue(raw.contains("ks1:"))
        val loaded = store.listConfigs()
        assertEquals("fake-google-secret-123", loaded[0].apiKey)
        assertEquals("fake-app-id-456", loaded[1].appId)
        assertEquals("fake-baidu-secret-789", loaded[1].appSecret)
        assertTrue(store.toPublic(loaded[0]).apiKeyConfigured)
    }

    @Test
    fun legacyPlaintextIsMigratedToEncrypted() {
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().putString(
            "engines_json",
            """[{"id":"g","kind":"GOOGLE","displayName":"G","endpoint":"","model":"","apiKey":"legacy-plain-key","appId":"","appSecret":""}]""",
        ).commit()
        val store = TranslationSettingsStore(context, FakeSecretBox())
        val loaded = store.listConfigs()
        assertEquals("legacy-plain-key", loaded[0].apiKey)
        val raw = rawPrefs()
        assertFalse(raw.contains("legacy-plain-key"))
        assertTrue(raw.contains("ks1:"))
        assertEquals("legacy-plain-key", store.listConfigs()[0].apiKey)
    }

    @Test
    fun legacyPlaintextIsDroppedIfEncryptionUnavailable() {
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().putString(
            "engines_json",
            """[{"id":"g","kind":"GOOGLE","displayName":"G","endpoint":"","model":"","apiKey":"legacy-plain-key","appId":"","appSecret":""}]""",
        ).commit()
        val store = TranslationSettingsStore(context, FakeSecretBox(available = false))
        store.listConfigs()
        // The plaintext must not stay on disk; it is removed rather than kept unencrypted.
        assertFalse(rawPrefs().contains("legacy-plain-key"))
        assertNull(store.listConfigs()[0].apiKey)
    }

    @Test
    fun saveFailsWithoutWritingPlaintextWhenEncryptionUnavailable() {
        val store = TranslationSettingsStore(context, FakeSecretBox(available = false))
        try {
            store.saveConfigs(listOf(StoredEngine("g", EngineKind.GOOGLE, "G", apiKey = "fake-secret")))
            fail("expected failure")
        } catch (e: IllegalStateException) {
            // expected
        }
        assertFalse(rawPrefs().contains("fake-secret"))
    }
}
