package net.zzr.thunderbird.translate.providers

import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.TranslationEngine
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.api.TranslationResult
import net.zzr.thunderbird.translate.internal.SimpleJson
import net.zzr.thunderbird.translate.internal.TranslationPolicy
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

class BaiduTranslateProvider(
    private val stored: StoredEngine,
    client: OkHttpClient = GoogleTranslateProvider.defaultClient(),
) : TranslationEngine {
    override val config: EngineConfig = EngineConfig(
        id = stored.id,
        kind = stored.kind,
        displayName = stored.displayName,
        endpoint = stored.endpoint,
        apiKeyConfigured = !stored.appId.isNullOrBlank() && !stored.appSecret.isNullOrBlank(),
    )

    private val client: OkHttpClient = ProviderHttp.secureClient(client)

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        val appId = stored.appId ?: throw TranslationError.NotConfigured("请先配置百度 APP ID")
        val secret = stored.appSecret ?: throw TranslationError.NotConfigured("请先配置百度密钥")
        val endpoint = stored.endpoint ?: DEFAULT_ENDPOINT
        ProviderHttp.requireSecureUrl(endpoint)
        val q = TranslationPolicy.enforceLength(request.content)
        val salt = System.currentTimeMillis().toString()
        val sign = md5(appId + q + salt + secret)
        val from = request.sourceLanguage ?: "auto"
        val to = if (request.targetLanguage.startsWith("zh")) "zh" else request.targetLanguage
        val form = FormBody.Builder()
            .add("q", q)
            .add("from", from)
            .add("to", to)
            .add("appid", appId)
            .add("salt", salt)
            .add("sign", sign)
            .build()
        val httpRequest = Request.Builder().url(endpoint).post(form).build()
        try {
            client.newCall(httpRequest).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val code = response.code
                when {
                    code == 401 || code == 403 -> throw TranslationError.Auth()
                    code == 429 -> throw TranslationError.RateLimited()
                    code == 408 || code == 504 -> throw TranslationError.Timeout("服务端超时 " + code)
                    code in 500..599 -> throw TranslationError.Network("服务端错误 " + code)
                    !response.isSuccessful -> throw TranslationError.Unknown("HTTP " + code)
                }
                if (SimpleJson.hasKey(raw, "error_code")) {
                    val code = SimpleJson.stringValue(raw, "error_code") ?: SimpleJson.intValue(raw, "error_code")?.toString()
                    val msg = SimpleJson.stringValue(raw, "error_msg") ?: "百度翻译错误"
                    when (code) {
                        "52003", "54001" -> throw TranslationError.Auth(msg)
                        "54003", "54004" -> throw TranslationError.RateLimited(msg)
                        else -> throw TranslationError.Unknown(msg)
                    }
                }
                val parts = SimpleJson.allObjectsInArray(raw, "trans_result")
                if (parts.isEmpty()) throw TranslationError.InvalidResponse("缺少 trans_result")
                val text = parts.mapNotNull { SimpleJson.stringValue(it, "dst") }.joinToString("\n")
                return TranslationResult(
                    translatedText = text,
                    detectedLanguage = SimpleJson.stringValue(raw, "from"),
                    providerId = stored.id,
                    providerDisplayName = stored.displayName,
                )
            }
        } catch (e: TranslationError) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw TranslationError.Timeout(cause = e)
        } catch (e: java.io.IOException) {
            throw TranslationError.Network(cause = e)
        }
    }

    override suspend fun testConnection(): Result<String> = runCatching {
        val result = translate(TranslationRequest(content = "Hello", targetLanguage = "zh-CN"))
        "OK: " + result.translatedText.take(80)
    }

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://fanyi-api.baidu.com/api/trans/vip/translate"
    }
}
