package net.zzr.thunderbird.translate.internal

import kotlinx.coroutines.runBlocking
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.providers.BaiduTranslateProvider
import net.zzr.thunderbird.translate.providers.CustomHttpProvider
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SimpleJsonUnicodeTest {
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

    private fun bs(n: Int) = "\\".repeat(n)

    @Test
    fun baiduUnicodeEscapedResponseIsDecodedToChinese() = runBlocking {
        // Shape of a real Baidu response: every non-ASCII character is written as \uXXXX.
        server.enqueue(
            MockResponse().setBody(
                "{\"from\":\"en\",\"to\":\"zh\",\"trans_result\":[" +
                    "{\"src\":\"Hello\",\"dst\":\"\\u4f60\\u597d\"}," +
                    "{\"src\":\"We are ready\",\"dst\":\"\\u6211\\u4eec\\u51c6\\u5907\\u597d\\u4e86\\u3002\"}]}",
            ),
        )
        val stored = StoredEngine(
            id = "baidu",
            kind = EngineKind.BAIDU,
            displayName = "百度翻译",
            endpoint = server.url("/api/trans/vip/translate").toString(),
            appId = "fake-app-id",
            appSecret = "fake-secret",
        )
        val result = BaiduTranslateProvider(stored).translate(TranslationRequest(content = "Hello"))
        assertEquals("你好\n我们准备好了。", result.translatedText)
    }

    @Test
    fun stringValueDecodesUnicodeEscapesAndSurrogatePairs() {
        assertEquals("我们", SimpleJson.stringValue("{\"dst\":\"\\u6211\\u4eec\"}", "dst"))
        assertEquals("我们", SimpleJson.stringValue("{\"dst\":\"\\u6211\\u4EEC\"}", "dst"))
        // U+1F600 is the surrogate pair D83D DE00.
        assertEquals("笑\uD83D\uDE00", SimpleJson.stringValue("{\"dst\":\"\\u7b11\\uD83D\\uDE00\"}", "dst"))
    }

    @Test
    fun topLevelStringUsedByCustomApiDecodesUnicodeEscapes() {
        assertEquals("我们\uD83D\uDE00", SimpleJson.topLevelString("{\"translatedText\":\"\\u6211\\u4eec\\ud83d\\ude00\"}", "translatedText"))
        assertEquals(
            "译文",
            CustomHttpProvider.extractTranslation("{\"data\":{\"translatedText\":\"\\u8bd1\\u6587\"}}"),
        )
    }

    @Test
    fun escapedBackslashIsNotDecodedAsUnicodeOrControlEscape() {
        // JSON "\\u6211" is the literal text \u6211.
        assertEquals(bs(1) + "u6211", SimpleJson.stringValue("{\"dst\":\"" + bs(2) + "u6211\"}", "dst"))
        assertEquals(bs(1) + "u6211", SimpleJson.topLevelString("{\"translatedText\":\"" + bs(2) + "u6211\"}", "translatedText"))
        // JSON "\\n" is backslash + n, not a newline.
        assertEquals(bs(1) + "n", SimpleJson.stringValue("{\"dst\":\"" + bs(2) + "n\"}", "dst"))
        // JSON "\\\n" is a backslash followed by a newline.
        assertEquals(bs(1) + "\n", SimpleJson.stringValue("{\"dst\":\"" + bs(3) + "n\"}", "dst"))
        // JSON "\\\\u6211" is two backslashes + u6211.
        assertEquals(bs(2) + "u6211", SimpleJson.stringValue("{\"dst\":\"" + bs(4) + "u6211\"}", "dst"))
    }

    @Test
    fun otherEscapesAndInvalidEscapes() {
        assertEquals("a/b\"c\bd\u000Ce", SimpleJson.stringValue("{\"k\":\"a\\/b\\\"c\\bd\\fe\"}", "k"))
        assertEquals("line1\nline2\tend", SimpleJson.stringValue("{\"k\":\"line1\\nline2\\tend\"}", "k"))
        // Truncated or non-hex \u is kept as written.
        assertEquals("\\u12", SimpleJson.stringValue("{\"k\":\"\\u12\"}", "k"))
        assertEquals("\\uZZZZ", SimpleJson.stringValue("{\"k\":\"\\uZZZZ\"}", "k"))
        // Escaped quote does not end the string.
        assertEquals("他说\"好\"", SimpleJson.stringValue("{\"k\":\"\\u4ed6\\u8bf4\\\"\\u597d\\\"\"}", "k"))
    }
}
