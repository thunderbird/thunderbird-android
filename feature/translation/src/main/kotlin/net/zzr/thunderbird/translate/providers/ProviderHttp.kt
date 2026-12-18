package net.zzr.thunderbird.translate.providers

import java.net.URI
import net.zzr.thunderbird.translate.api.TranslationError
import okhttp3.OkHttpClient
import okhttp3.Request

/** Shared HTTP helpers for translation providers. Never logs request headers or keys. */
internal object ProviderHttp {
    private const val MAX_RESPONSE_CHARS = 2_000_000
    private const val ERROR_PREVIEW_CHARS = 200
    private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1")

    /** HTTPS required; plain HTTP only allowed for local test servers. */
    fun requireSecureUrl(url: String) {
        val uri = try {
            URI(url.trim())
        } catch (e: Exception) {
            throw TranslationError.NotConfigured("接口地址无效")
        }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()?.removeSurrounding("[", "]")
        if (host.isNullOrBlank()) throw TranslationError.NotConfigured("接口地址无效")
        if (uri.userInfo != null) throw TranslationError.NotConfigured("接口地址不能包含用户名或密码")
        if (scheme == "https") return
        if (scheme == "http" && host in LOCAL_HOSTS) return
        throw TranslationError.NotConfigured("接口地址必须使用 HTTPS")
    }

    /**
     * Client that also enforces HTTPS on every redirect hop, so an HTTPS endpoint
     * cannot bounce a request (and its key/body) onto plain HTTP.
     */
    fun secureClient(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .addNetworkInterceptor { chain ->
            requireSecureUrl(chain.request().url.toString())
            chain.proceed(chain.request())
        }
        .build()

    fun execute(client: OkHttpClient, request: Request): String {
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (raw.length > MAX_RESPONSE_CHARS) throw TranslationError.InvalidResponse("响应过大")
                when (response.code) {
                    401, 403 -> throw TranslationError.Auth()
                    402 -> throw TranslationError.Quota()
                    429 -> throw TranslationError.RateLimited()
                    408, 504 -> throw TranslationError.Timeout("服务端超时 ${response.code}")
                    in 500..599 -> throw TranslationError.Network("服务端错误 ${response.code}")
                }
                if (!response.isSuccessful) {
                    throw TranslationError.Unknown("HTTP ${response.code}: ${raw.take(ERROR_PREVIEW_CHARS)}")
                }
                return raw
            }
        } catch (e: TranslationError) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw TranslationError.Timeout(cause = e)
        } catch (e: java.io.InterruptedIOException) {
            throw TranslationError.Timeout(cause = e)
        } catch (e: java.io.IOException) {
            throw TranslationError.Network(cause = e)
        }
    }
}
