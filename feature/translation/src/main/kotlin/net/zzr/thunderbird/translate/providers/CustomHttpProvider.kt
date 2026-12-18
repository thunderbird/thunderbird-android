package net.zzr.thunderbird.translate.providers

import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.EngineKind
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

class CustomHttpProvider(
    private val stored: StoredEngine,
    client: OkHttpClient = GoogleTranslateProvider.defaultClient(),
) : TranslationEngine {
    override val config: EngineConfig = EngineConfig(
        id = stored.id,
        kind = EngineKind.CUSTOM,
        displayName = stored.displayName,
        endpoint = stored.endpoint,
        apiKeyConfigured = !stored.endpoint.isNullOrBlank(),
    )

    private val client: OkHttpClient = ProviderHttp.secureClient(client)

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        val endpoint = stored.endpoint?.takeIf { it.isNotBlank() }
            ?: throw TranslationError.NotConfigured("请先配置自定义接口地址")
        ProviderHttp.requireSecureUrl(endpoint)
        val q = TranslationPolicy.enforceLength(request.content)
        val body = SimpleJson.obj(
            "text" to q,
            "source" to (request.sourceLanguage ?: "auto"),
            "target" to request.targetLanguage,
        )
        val builder = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(JSON))
            .header("Content-Type", "application/json")
        stored.apiKey?.takeIf { it.isNotBlank() }?.let { key ->
            builder.header("Authorization", "Bearer " + key)
        }
        try {
            client.newCall(builder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val code = response.code
                when {
                    code == 401 || code == 403 -> throw TranslationError.Auth()
                    code == 429 -> throw TranslationError.RateLimited()
                    code == 408 || code == 504 -> throw TranslationError.Timeout("服务端超时 " + code)
                    code in 500..599 -> throw TranslationError.Network("服务端错误 " + code)
                    !response.isSuccessful -> throw TranslationError.Unknown("HTTP " + code + ": " + raw.take(200))
                }
                val text = extractTranslation(raw)
                    ?: throw TranslationError.InvalidResponse("需要字符串类型的 translatedText 或 translation 字段")
                return TranslationResult(
                    translatedText = text,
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
        /**
         * Only string values count as a translation. An object/array value (e.g. {"data": {...}})
         * is never returned as the translated text; if "data" is an object, a string
         * translatedText/translation inside it is accepted.
         */
        internal fun extractTranslation(raw: String): String? {
            SimpleJson.topLevelString(raw, "translatedText")?.let { return it }
            SimpleJson.topLevelString(raw, "translation")?.let { return it }
            SimpleJson.topLevelString(raw, "data")?.let { return it }
            val dataObject = SimpleJson.topLevelObject(raw, "data")
            if (dataObject != null) {
                SimpleJson.topLevelString(dataObject, "translatedText")?.let { return it }
                SimpleJson.topLevelString(dataObject, "translation")?.let { return it }
            }
            return null
        }

        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
