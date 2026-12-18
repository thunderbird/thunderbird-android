package net.zzr.thunderbird.translate.providers

import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** HTTPS enforcement, OpenAI base URL / optional key, custom data object. Local MockWebServer only. */
class ProviderSecurityAndParsingTest {

    private fun google(endpoint: String) = StoredEngine("g", EngineKind.GOOGLE, "G", endpoint = endpoint, apiKey = "fake-google")
    private fun baidu(endpoint: String) = StoredEngine("b", EngineKind.BAIDU, "B", endpoint = endpoint, appId = "fake-id", appSecret = "fake-secret")
    private fun openai(endpoint: String, key: String? = null) = StoredEngine("o", EngineKind.OPENAI_COMPATIBLE, "O", endpoint = endpoint, model = "m", apiKey = key)
    private fun custom(endpoint: String) = StoredEngine("c", EngineKind.CUSTOM, "C", endpoint = endpoint)

    private suspend fun expectRejected(block: suspend () -> Unit) {
        try {
            block()
            fail("expected NotConfigured for insecure URL")
        } catch (e: TranslationError.NotConfigured) {
            assertTrue(e.message!!.contains("HTTPS"))
        }
    }

    @Test
    fun secureUrlRules() {
        ProviderHttp.requireSecureUrl("https://example.com/v1")
        ProviderHttp.requireSecureUrl("http://localhost:8080/x")
        ProviderHttp.requireSecureUrl("http://127.0.0.1/x")
        ProviderHttp.requireSecureUrl("http://10.0.2.2:1234/x")
        ProviderHttp.requireSecureUrl("http://[::1]:1234/x")
        for (bad in listOf("http://example.com/x", "http://localhost.evil.com/x", "ftp://localhost/x", "https://user:pw@example.com/x", "not a url")) {
            try {
                ProviderHttp.requireSecureUrl(bad)
                fail("should reject $bad")
            } catch (e: TranslationError.NotConfigured) {
                // expected
            }
        }
    }

    @Test
    fun allFourProvidersRejectPlainHttpBeforeSending() = runBlocking {
        val http = "http://example.invalid/translate"
        expectRejected { GoogleTranslateProvider(google(http)).translate(TranslationRequest("Hello")) }
        expectRejected { BaiduTranslateProvider(baidu(http)).translate(TranslationRequest("Hello")) }
        expectRejected { OpenAiCompatibleProvider(openai(http, "fake")).translate(TranslationRequest("Hello")) }
        expectRejected { CustomHttpProvider(custom(http)).translate(TranslationRequest("Hello")) }
    }

    @Test
    fun redirectToPlainHttpIsBlocked() = runBlocking {
        val target = MockWebServer().apply { start() }
        val source = MockWebServer().apply { start() }
        try {
            // Redirect to a non-local plain HTTP host; must be refused before that request is made.
            source.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "http://example.invalid/leak"))
            try {
                CustomHttpProvider(custom(source.url("/c").toString())).translate(TranslationRequest("Hello"))
                fail("expected failure")
            } catch (e: TranslationError) {
                assertTrue(e is TranslationError.NotConfigured)
            }
            assertEquals(0, target.requestCount)
        } finally {
            source.shutdown()
            target.shutdown()
        }
    }

    @Test
    fun openAiBaseUrlEndingInV1IsCompleted() {
        assertEquals("https://api.example.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.example.com/v1"))
        assertEquals("https://api.example.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.example.com/v1/"))
        assertEquals("https://api.example.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint(" https://api.example.com/v1/chat/completions "))
        assertEquals("https://proxy.example.com/custom", OpenAiCompatibleProvider.normalizeEndpoint("https://proxy.example.com/custom"))
        assertEquals("https://api.deepseek.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.deepseek.com"))
        assertEquals("https://api.deepseek.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.deepseek.com/"))
        assertEquals("https://api.openai.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.openai.com"))
        assertEquals("https://api.example.com/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("https://api.example.com/v1/chat/completions/"))
        assertEquals("https://proxy.example.com/openai/v2/chat", OpenAiCompatibleProvider.normalizeEndpoint("https://proxy.example.com/openai/v2/chat"))
        assertEquals("http://127.0.0.1:8080/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("http://127.0.0.1:8080"))
        assertEquals("http://127.0.0.1:8080/v1/chat/completions", OpenAiCompatibleProvider.normalizeEndpoint("http://127.0.0.1:8080/"))
    }

    @Test
    fun openAiWorksWithoutApiKeyAndAppendsCompletions() = runBlocking {
        val server = MockWebServer().apply { start() }
        try {
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"role":"assistant","content":"你好"}}]}"""))
            val base = server.url("/v1").toString()
            val result = OpenAiCompatibleProvider(openai(base, null)).translate(TranslationRequest("Hello"))
            assertEquals("你好", result.translatedText)
            val recorded = server.takeRequest()
            assertEquals("/v1/chat/completions", recorded.path)
            assertNull(recorded.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun customDataObjectIsNotMistakenForTranslation() {
        assertNull(CustomHttpProvider.extractTranslation("""{"data":{"foo":"bar"}}"""))
        assertNull(CustomHttpProvider.extractTranslation("""{"data":["你好"]}"""))
        assertNull(CustomHttpProvider.extractTranslation("""{"translatedText":{"x":"y"},"meta":{"translatedText":"nested"}}"""))
        assertEquals("你好", CustomHttpProvider.extractTranslation("""{"data":{"translatedText":"你好"}}"""))
        assertEquals("你好", CustomHttpProvider.extractTranslation("""{"data":"你好"}"""))
        assertEquals("你好", CustomHttpProvider.extractTranslation("""{"meta":{"data":"x"},"translation":"你好"}"""))
        assertEquals("a \"q\" }", CustomHttpProvider.extractTranslation("""{"translation":"a \"q\" }"}"""))
    }

    @Test
    fun customDataObjectResponseFailsInsteadOfShowingJson() = runBlocking {
        val server = MockWebServer().apply { start() }
        try {
            server.enqueue(MockResponse().setBody("""{"data":{"foo":"bar"}}"""))
            try {
                CustomHttpProvider(custom(server.url("/c").toString())).translate(TranslationRequest("Hello"))
                fail("expected InvalidResponse")
            } catch (e: TranslationError.InvalidResponse) {
                // expected
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun baiduAndCustomClientErrorsAreNotTreatedAsNoResponse() = runBlocking {
        val server = MockWebServer().apply { start() }
        try {
            server.enqueue(MockResponse().setResponseCode(404))
            try {
                BaiduTranslateProvider(baidu(server.url("/b").toString())).translate(TranslationRequest("Hello"))
                fail("expected error")
            } catch (e: TranslationError) {
                assertTrue(e is TranslationError.Unknown)
            }
            server.enqueue(MockResponse().setResponseCode(503))
            try {
                CustomHttpProvider(custom(server.url("/c").toString())).translate(TranslationRequest("Hello"))
                fail("expected error")
            } catch (e: TranslationError) {
                assertTrue(e is TranslationError.Network)
            }
        } finally {
            server.shutdown()
        }
    }
}
