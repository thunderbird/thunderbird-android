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

class OpenAiCompatibleProvider(
    private val stored: StoredEngine,
    client: OkHttpClient = GoogleTranslateProvider.defaultClient(),
) : TranslationEngine {
    override val config: EngineConfig = EngineConfig(
        id = stored.id,
        kind = stored.kind,
        displayName = stored.displayName,
        endpoint = stored.endpoint,
        model = stored.model,
        apiKeyConfigured = !stored.endpoint.isNullOrBlank(),
    )

    private val client: OkHttpClient = ProviderHttp.secureClient(client)

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        // API Key is optional: self-hosted or reverse-proxy endpoints may not need one.
        val apiKey = stored.apiKey?.takeIf { it.isNotBlank() }
        val endpoint = normalizeEndpoint(
            stored.endpoint?.takeIf { it.isNotBlank() }
                ?: throw TranslationError.NotConfigured("请先配置接口地址"),
        )
        ProviderHttp.requireSecureUrl(endpoint)
        val model = stored.model?.takeIf { it.isNotBlank() } ?: "gpt-4o-mini"
        val q = TranslationPolicy.enforceLength(request.content)
        val system = "You are a translation engine. Translate the user text into Simplified Chinese. Return only the translation, without quotes or commentary."
        val messages = SimpleJson.arr(
            listOf(
                SimpleJson.obj("role" to "system", "content" to system),
                SimpleJson.obj("role" to "user", "content" to q),
            ),
        )
        val body = "{" +
            "\"model\":\"" + SimpleJson.escape(model) + "\"," +
            "\"messages\":" + messages + "," +
            "\"temperature\":0" +
            "}"
        val builder = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(JSON))
            .header("Content-Type", "application/json")
        if (apiKey != null) builder.header("Authorization", "Bearer " + apiKey)
        val httpRequest = builder.build()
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
                val first = SimpleJson.firstObjectInArray(raw, "choices")
                    ?: throw TranslationError.InvalidResponse("缺少 choices")
                // message is nested object; extract content from whole choice blob
                val text = SimpleJson.stringValue(first, "content")?.trim().orEmpty()
                if (text.isEmpty()) throw TranslationError.InvalidResponse("空译文")
                return TranslationResult(
                    translatedText = text,
                    providerId = stored.id,
                    providerDisplayName = stored.displayName,
                    model = model,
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
         * Completes an OpenAI-compatible endpoint.
         * Already ending in /chat/completions: unchanged, trailing slash removed.
         * Ending in /v1: append /chat/completions.
         * Root only (no path, or only /): append /v1/chat/completions.
         * Any other custom path: unchanged.
         */
        fun normalizeEndpoint(endpoint: String): String {
            val trimmed = endpoint.trim().trimEnd('/')
            if (trimmed.endsWith("/chat/completions")) return trimmed
            if (trimmed.endsWith("/v1")) return trimmed + "/chat/completions"
            if (isRootOnly(trimmed)) return trimmed + "/v1/chat/completions"
            return trimmed
        }

        private fun isRootOnly(endpoint: String): Boolean {
            val uri = runCatching { java.net.URI(endpoint) }.getOrNull() ?: return false
            if (uri.host.isNullOrBlank()) return false
            if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) return false
            val path = uri.path.orEmpty()
            return path.isEmpty() || path == "/"
        }

        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
