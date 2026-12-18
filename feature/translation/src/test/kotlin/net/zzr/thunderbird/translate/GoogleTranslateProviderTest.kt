package net.zzr.thunderbird.translate

import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.providers.GoogleTranslateProvider
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleTranslateProviderTest {
    @Test
    fun translatesViaMockServer() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setBody("""{"data":{"translations":[{"translatedText":"你好","detectedSourceLanguage":"en"}]}}""")
                .addHeader("Content-Type", "application/json"),
        )
        server.start()
        try {
            val stored = StoredEngine(
                id = "g",
                kind = EngineKind.GOOGLE,
                displayName = "Google",
                endpoint = server.url("/translate").toString().trimEnd('/'),
                apiKey = "test-key-not-real",
            )
            // endpoint in provider appends ?key=
            val provider = GoogleTranslateProvider(stored)
            // Our provider uses endpoint?key= and POSTs to it. Point endpoint to mock base + path
            val stored2 = stored.copy(endpoint = server.url("/language/translate/v2").toString().trimEnd('/'))
            val p = GoogleTranslateProvider(stored2)
            val result = p.translate(TranslationRequest(content = "Hello"))
            assertEquals("你好", result.translatedText)
            val recorded = server.takeRequest()
            assertTrue(recorded.path!!.contains("key=test-key-not-real"))
        } finally {
            server.shutdown()
        }
    }
}
