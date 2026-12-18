package net.zzr.thunderbird.translate.api

enum class EngineKind {
    GOOGLE,
    BAIDU,
    OPENAI_COMPATIBLE,
    CUSTOM,
}

enum class PrimaryEngineChoice {
    GOOGLE,
    BAIDU,
}

data class EngineConfig(
    val id: String,
    val kind: EngineKind,
    val displayName: String,
    val endpoint: String? = null,
    val model: String? = null,
    val apiKeyConfigured: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
)

data class TranslationRequest(
    val content: String,
    val sourceLanguage: String? = null,
    val targetLanguage: String = "zh-CN",
    val messageStableId: String? = null,
    val contentHash: String? = null,
)

data class TranslationResult(
    val translatedText: String,
    val detectedLanguage: String? = null,
    val providerId: String,
    val providerDisplayName: String,
    val model: String? = null,
    val cached: Boolean = false,
    val usedFallback: Boolean = false,
    val fallbackReason: String? = null,
)

sealed class TranslationError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NotConfigured(message: String = "翻译引擎未配置") : TranslationError(message)
    class Auth(message: String = "API Key 无效或未授权") : TranslationError(message)
    class Network(message: String = "网络错误", cause: Throwable? = null) : TranslationError(message, cause)
    class Timeout(message: String = "翻译服务超时", cause: Throwable? = null) : TranslationError(message, cause)
    class RateLimited(message: String = "请求过于频繁") : TranslationError(message)
    class Quota(message: String = "配额不足") : TranslationError(message)
    class InvalidResponse(message: String = "服务返回无法解析") : TranslationError(message)
    class Cancelled(message: String = "已取消") : TranslationError(message)
    class ContentTooLong(message: String = "正文过长") : TranslationError(message)
    class Unknown(message: String, cause: Throwable? = null) : TranslationError(message, cause)
}

interface TranslationEngine {
    val config: EngineConfig
    suspend fun translate(request: TranslationRequest): TranslationResult
    suspend fun testConnection(): Result<String>
}
