package net.zzr.thunderbird.translate.providers

import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.TranslationEngine
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.api.TranslationResult
import net.zzr.thunderbird.translate.internal.SimpleJson
import net.zzr.thunderbird.translate.internal.TranslationPolicy
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class GoogleTranslateProvider(
    private val stored: StoredEngine,
    client: OkHttpClient = defaultClient(),
) : TranslationEngine {
    override val config: EngineConfig = EngineConfig(
        id = stored.id,
        kind = stored.kind,
        displayName = stored.displayName,
        endpoint = stored.endpoint,
        apiKeyConfigured = !stored.apiKey.isNullOrBlank(),
    )

    private val client: OkHttpClient = ProviderHttp.secureClient(client)

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        val apiKey = stored.apiKey ?: throw TranslationError.NotConfigured("请先配置 Google API Key")
        val endpoint = (stored.endpoint ?: DEFAULT_ENDPOINT).trimEnd('/')
        ProviderHttp.requireSecureUrl(endpoint)
        val q = TranslationPolicy.enforceLength(request.content)
        val target = if (request.targetLanguage.startsWith("zh")) "zh-CN" else request.targetLanguage
        val url = endpoint + "?key=" + apiKey
        val bodyJson = SimpleJson.obj(
            "q" to q,
            "target" to target,
            "format" to "text",
            "source" to request.sourceLanguage,
        )
        val httpRequest = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody(JSON))
            .header("Content-Type", "application/json; charset=utf-8")
            .build()
        try {
            client.newCall(httpRequest).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                when (response.code) {
                    401, 403 -> throw TranslationError.Auth()
                    429 -> throw TranslationError.RateLimited()
                    in 500..599 -> throw TranslationError.Network("服务端错误 " + response.code)
                }
                if (!response.isSuccessful) {
                    throw TranslationError.Unknown("HTTP " + response.code + ": " + raw.take(200))
                }
                val first = SimpleJson.firstObjectInArray(raw, "translations")
                    ?: throw TranslationError.InvalidResponse("缺少 translations")
                val translated = SimpleJson.stringValue(first, "translatedText")
                    ?: throw TranslationError.InvalidResponse("缺少 translatedText")
                return TranslationResult(
                    translatedText = translated,
                    detectedLanguage = SimpleJson.stringValue(first, "detectedSourceLanguage"),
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

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        const val DEFAULT_ENDPOINT = "https://translation.googleapis.com/language/translate/v2"
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TranslationPolicy.CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(TranslationPolicy.READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }
}
