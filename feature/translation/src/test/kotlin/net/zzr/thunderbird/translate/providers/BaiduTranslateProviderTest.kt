package net.zzr.thunderbird.translate.providers

import java.net.URLDecoder
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class BaiduTranslateProviderTest {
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

    private fun baidu() = StoredEngine(
        id = "baidu",
        kind = EngineKind.BAIDU,
        displayName = "百度翻译",
        endpoint = server.url("/api/trans/vip/translate").toString(),
        appId = "fake-app-id",
        appSecret = "fake-secret",
    )

    private fun md5(s: String) = MessageDigest.getInstance("MD5").digest(s.toByteArray())
        .joinToString("") { "%02x".format(it) }

    @Test
    fun translatesAndSignsRequest() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"from":"en","to":"zh","trans_result":[{"src":"Hello","dst":"你好"},{"src":"World","dst":"世界"}]}""",
            ),
        )
        val result = BaiduTranslateProvider(baidu()).translate(TranslationRequest(content = "Hello\nWorld"))
        assertEquals("你好\n世界", result.translatedText)
        val form = server.takeRequest().body.readUtf8().split("&").associate {
            val (k, v) = it.split("=", limit = 2)
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
        }
        assertEquals("fake-app-id", form["appid"])
        assertEquals("zh", form["to"])
        assertEquals(md5("fake-app-id" + form["q"] + form["salt"] + "fake-secret"), form["sign"])
    }

    @Test
    fun badSignatureMapsToAuth() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"error_code":"54001","error_msg":"Invalid Sign"}"""))
        try {
            BaiduTranslateProvider(baidu()).translate(TranslationRequest(content = "Hello"))
            fail("expected error")
        } catch (e: TranslationError.Auth) {
            // expected
        }
    }
}
