package net.zzr.thunderbird.translate.providers

import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** MockWebServer only; no real network and no real API keys. */
class AiAndCustomProviderTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun openAi(key: String? = "fake-test-key") = StoredEngine(
        id = "ai",
        kind = EngineKind.OPENAI_COMPATIBLE,
        displayName = "AI",
        endpoint = server.url("/v1/chat/completions").toString(),
        model = "test-model",
        apiKey = key,
    )

    private fun custom(key: String? = null) = StoredEngine(
        id = "custom",
        kind = EngineKind.CUSTOM,
        displayName = "Custom",
        endpoint = server.url("/translate").toString(),
        apiKey = key,
    )

    @Test
    fun openAiParsesChatCompletion() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"choices":[{"message":{"role":"assistant","content":"你好，世界"}}]}""",
            ),
        )
        val result = OpenAiCompatibleProvider(openAi()).translate(TranslationRequest(content = "Hello, world"))
        assertEquals("你好，世界", result.translatedText)
        assertEquals("test-model", result.model)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("Bearer fake-test-key", recorded.getHeader("Authorization"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"model\":\"test-model\""))
        assertTrue(body.contains("Hello, world"))
    }

    @Test
    fun openAiUnauthorizedMapsToAuth() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"bad key"}}"""))
        try {
            OpenAiCompatibleProvider(openAi()).translate(TranslationRequest(content = "Hello"))
            fail("expected error")
        } catch (e: TranslationError.Auth) {
            // expected
        }
    }

    @Test
    fun openAiServerErrorMapsToNetwork() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        try {
            OpenAiCompatibleProvider(openAi()).translate(TranslationRequest(content = "Hello"))
            fail("expected error")
        } catch (e: TranslationError.Network) {
            // expected
        }
    }

    @Test
    fun openAiTestConnectionReportsResult() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"你好"}}]}"""))
        val result = OpenAiCompatibleProvider(openAi()).testConnection()
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().contains("你好"))
    }

    @Test
    fun customParsesTranslatedTextAndSendsExpectedBody() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"translatedText":"你好"}"""))
        val result = CustomHttpProvider(custom("fake-custom-key")).translate(TranslationRequest(content = "Hello"))
        assertEquals("你好", result.translatedText)
        val recorded = server.takeRequest()
        assertEquals("Bearer fake-custom-key", recorded.getHeader("Authorization"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"text\":\"Hello\""))
        assertTrue(body.contains("\"target\":\"zh-CN\""))
        assertTrue(body.contains("\"source\":\"auto\""))
    }

    @Test
    fun customParsesTranslationField() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"translation":"早上好"}"""))
        val result = CustomHttpProvider(custom()).translate(TranslationRequest(content = "Good morning"))
        assertEquals("早上好", result.translatedText)
        assertFalse(server.takeRequest().headers.names().contains("Authorization"))
    }

    @Test
    fun customRejectsUnknownResponseShape() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"foo":"bar"}"""))
        try {
            CustomHttpProvider(custom()).translate(TranslationRequest(content = "Hello"))
            fail("expected error")
        } catch (e: TranslationError.InvalidResponse) {
            // expected
        }
    }
}
