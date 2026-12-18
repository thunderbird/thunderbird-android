package net.zzr.thunderbird.translate.internal

import android.content.Context
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.PrimaryEngineChoice
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.settings.FakeSecretBox
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TranslationManagerFallbackTest {
    private lateinit var primary: MockWebServer
    private lateinit var fallback: MockWebServer
    private lateinit var store: TranslationSettingsStore

    @Before
    fun setUp() {
        primary = MockWebServer().apply { start() }
        fallback = MockWebServer().apply { start() }
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tt_translation_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        store = TranslationSettingsStore(context, FakeSecretBox())
        store.saveConfigs(
            listOf(
                StoredEngine(
                    id = "google-default",
                    kind = EngineKind.GOOGLE,
                    displayName = "Google",
                    endpoint = primary.url("/language/translate/v2").toString().trimEnd('/'),
                    apiKey = "fake-google-key",
                ),
                StoredEngine(
                    id = "ai-1",
                    kind = EngineKind.OPENAI_COMPATIBLE,
                    displayName = "My AI",
                    endpoint = fallback.url("/v1/chat/completions").toString(),
                    model = "m",
                    apiKey = "fake-ai-key",
                ),
            ),
        )
        store.setPrimaryEngineChoice(PrimaryEngineChoice.GOOGLE)
        store.setFallbackEngineId("ai-1")
    }

    @After
    fun tearDown() {
        primary.shutdown()
        fallback.shutdown()
    }

    @Test
    fun noPrimaryChosenMeansNoRequest() = runBlocking {
        store.setPrimaryEngineChoice(null)
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1")
        assertTrue(result.exceptionOrNull() is TranslationError.NotConfigured)
        assertEquals(0, primary.requestCount)
        assertEquals(0, fallback.requestCount)
    }

    @Test
    fun primarySuccessDoesNotUseFallback() = runBlocking {
        primary.enqueue(MockResponse().setBody("""{"data":{"translations":[{"translatedText":"你好"}]}}"""))
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1").getOrThrow()
        assertEquals("你好", result.translatedText)
        assertFalse(result.usedFallback)
        assertEquals(0, fallback.requestCount)
    }

    @Test
    fun primaryServerErrorFallsBackToSelectedAiAndMarksIt() = runBlocking {
        primary.enqueue(MockResponse().setResponseCode(503))
        fallback.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"你好"}}]}"""))
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1").getOrThrow()
        assertEquals("你好", result.translatedText)
        assertTrue(result.usedFallback)
        assertTrue(result.fallbackReason!!.contains("My AI"))
        assertEquals(1, fallback.requestCount)
        // HTML was stripped before sending
        assertFalse(primary.takeRequest().body.readUtf8().contains("<p>"))
    }

    @Test
    fun primaryAuthErrorDoesNotFallBack() = runBlocking {
        primary.enqueue(MockResponse().setResponseCode(403))
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1")
        assertTrue(result.exceptionOrNull() is TranslationError.Auth)
        assertEquals(0, fallback.requestCount)
    }

    @Test
    fun primaryFailureWithoutFallbackConfiguredFails() = runBlocking {
        store.setFallbackEngineId(null)
        primary.enqueue(MockResponse().setResponseCode(500))
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1")
        assertTrue(result.isFailure)
        assertEquals(0, fallback.requestCount)
    }

    @Test
    fun secondCallHitsCache() = runBlocking {
        primary.enqueue(MockResponse().setBody("""{"data":{"translations":[{"translatedText":"你好"}]}}"""))
        val manager = TranslationManager(store)
        manager.translateEmailBody("Hello", "m1").getOrThrow()
        val second = manager.translateEmailBody("Hello", "m1").getOrThrow()
        assertTrue(second.cached)
        assertEquals(1, primary.requestCount)
    }

    @Test
    fun primaryUnknownErrorDoesNotFallBack() = runBlocking {
        primary.enqueue(MockResponse().setResponseCode(404))
        val result = TranslationManager(store).translateEmailBody("<p>Hello</p>", "m1")
        assertTrue(result.exceptionOrNull() is TranslationError.Unknown)
        assertEquals(0, fallback.requestCount)
    }

    @Test
    fun chosenEngineUsesOnlyItsOwnConfigAndNoFallback() = runBlocking {
        // Chosen AI fails with 503: no fallback to anything else, primary is not called.
        fallback.enqueue(MockResponse().setResponseCode(503))
        val manager = TranslationManager(store)
        val failed = manager.translateEmailBody("<p>Hello</p>", "m1", engineId = "ai-1")
        assertTrue(failed.isFailure)
        assertEquals(0, primary.requestCount)
        assertEquals(1, fallback.requestCount)
        val sent = fallback.takeRequest()
        assertEquals("Bearer fake-ai-key", sent.getHeader("Authorization"))

        // Chosen AI succeeds; its result is cached per engine, not shared with automatic mode.
        fallback.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"AI译文"}}]}"""))
        val ok = manager.translateEmailBody("<p>Hello</p>", "m1", engineId = "ai-1").getOrThrow()
        assertEquals("AI译文", ok.translatedText)
        assertFalse(ok.usedFallback)

        primary.enqueue(MockResponse().setBody("""{"data":{"translations":[{"translatedText":"主引擎译文"}]}}"""))
        val auto = manager.translateEmailBody("<p>Hello</p>", "m1").getOrThrow()
        assertEquals("主引擎译文", auto.translatedText)
        assertFalse(auto.cached)

        val missing = manager.translateEmailBody("<p>Hello</p>", "m1", engineId = "does-not-exist")
        assertTrue(missing.exceptionOrNull() is TranslationError.NotConfigured)
    }
}
