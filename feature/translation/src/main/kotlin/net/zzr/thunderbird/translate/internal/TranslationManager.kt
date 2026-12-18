package net.zzr.thunderbird.translate.internal

import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.PrimaryEngineChoice
import net.zzr.thunderbird.translate.api.TranslationEngine
import net.zzr.thunderbird.translate.api.TranslationError
import net.zzr.thunderbird.translate.api.TranslationManagerApi
import net.zzr.thunderbird.translate.api.TranslationRequest
import net.zzr.thunderbird.translate.api.TranslationResult
import net.zzr.thunderbird.translate.providers.BaiduTranslateProvider
import net.zzr.thunderbird.translate.providers.CustomHttpProvider
import net.zzr.thunderbird.translate.providers.GoogleTranslateProvider
import net.zzr.thunderbird.translate.providers.OpenAiCompatibleProvider
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import okhttp3.OkHttpClient

class TranslationManager(
    private val store: TranslationSettingsStore,
    private val client: OkHttpClient = GoogleTranslateProvider.defaultClient(),
    private val cache: TranslationCache = TranslationCache(),
) : TranslationManagerApi {

    init {
        store.ensureDefaults()
    }

    override fun getPrimaryEngineChoice(): PrimaryEngineChoice? = store.getPrimaryEngineChoice()
    override fun getFallbackEngineId(): String? = store.getFallbackEngineId()
    override fun listEngines(): List<EngineConfig> = store.listConfigs().map { store.toPublic(it) }
    override fun privacyAcceptedFor(engineId: String): Boolean = store.privacyAccepted(engineId)
    override fun acceptPrivacy(engineId: String) = store.acceptPrivacy(engineId)

    fun createEngine(stored: StoredEngine): TranslationEngine = when (stored.kind) {
        EngineKind.GOOGLE -> GoogleTranslateProvider(stored, client)
        EngineKind.BAIDU -> BaiduTranslateProvider(stored, client)
        EngineKind.OPENAI_COMPATIBLE -> OpenAiCompatibleProvider(stored, client)
        EngineKind.CUSTOM -> CustomHttpProvider(stored, client)
    }

    suspend fun testEngine(id: String): Result<String> {
        val stored = store.listConfigs().find { it.id == id }
            ?: return Result.failure(TranslationError.NotConfigured("找不到引擎配置"))
        return createEngine(stored).testConnection()
    }

    override suspend fun translateEmailBody(
        plainText: String,
        messageStableId: String?,
        forceRefresh: Boolean,
        engineId: String?,
    ): Result<TranslationResult> {
        val text = HtmlTextExtractor.toPlainText(plainText)
        if (text.isBlank()) {
            return Result.failure(TranslationError.InvalidResponse("邮件正文为空，无法翻译"))
        }
        if (engineId != null) {
            return translateWithChosenEngine(text, messageStableId, forceRefresh, engineId)
        }
        val primaryChoice = store.getPrimaryEngineChoice()
            ?: return Result.failure(TranslationError.NotConfigured("请先在设置里选择主引擎（Google 或百度）"))
        val primaryStored = store.listConfigs().firstOrNull {
            when (primaryChoice) {
                PrimaryEngineChoice.GOOGLE -> it.kind == EngineKind.GOOGLE
                PrimaryEngineChoice.BAIDU -> it.kind == EngineKind.BAIDU
            }
        } ?: return Result.failure(TranslationError.NotConfigured("未找到主引擎配置"))

        val fallbackId = store.getFallbackEngineId()
        val cacheEngineKey = primaryStored.id + (fallbackId ?: "")
        if (!forceRefresh) {
            val cached = cache.get(text, cacheEngineKey, "zh-CN")
            if (cached != null) {
                return Result.success(cached)
            }
        }

        val request = TranslationRequest(
            content = text,
            targetLanguage = "zh-CN",
            messageStableId = messageStableId,
            contentHash = TranslationCache.hash(text),
        )

        val primaryError: TranslationError = try {
            val primaryResult = createEngine(primaryStored).translate(request)
            cache.put(text, cacheEngineKey, "zh-CN", primaryResult)
            return Result.success(primaryResult)
        } catch (e: TranslationError) {
            e
        } catch (e: Exception) {
            return Result.failure(TranslationError.Unknown(e.message ?: "未知错误", e))
        }

        if (!shouldFallback(primaryError)) {
            return Result.failure(primaryError)
        }
        val fbId = fallbackId
            ?: return Result.failure(TranslationError.NotConfigured("主引擎无响应，且未配置备用 AI"))
        val fbStored = store.listConfigs().find { it.id == fbId }
            ?: return Result.failure(TranslationError.NotConfigured("备用引擎配置不存在"))
        if (fbStored.kind != EngineKind.OPENAI_COMPATIBLE && fbStored.kind != EngineKind.CUSTOM) {
            return Result.failure(TranslationError.NotConfigured("备用引擎必须是 OpenAI 兼容或自定义 API"))
        }

        return try {
            val fb = createEngine(fbStored).translate(request)
            val reason = "主引擎没有响应（" + (primaryError.message ?: "") + "），已改用备用 AI：" + fbStored.displayName
            val marked = fb.copy(usedFallback = true, fallbackReason = reason)
            cache.put(text, cacheEngineKey, "zh-CN", marked)
            Result.success(marked)
        } catch (e: TranslationError) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(TranslationError.Unknown(e.message ?: "未知错误", e))
        }
    }

    private suspend fun translateWithChosenEngine(
        text: String,
        messageStableId: String?,
        forceRefresh: Boolean,
        engineId: String,
    ): Result<TranslationResult> {
        val chosen = store.listConfigs().find { it.id == engineId }
            ?: return Result.failure(TranslationError.NotConfigured("所选引擎配置不存在"))
        val cacheEngineKey = "chosen:" + chosen.id
        if (!forceRefresh) {
            val cached = cache.get(text, cacheEngineKey, "zh-CN")
            if (cached != null) return Result.success(cached)
        }
        val request = TranslationRequest(
            content = text,
            targetLanguage = "zh-CN",
            messageStableId = messageStableId,
            contentHash = TranslationCache.hash(text),
        )
        return try {
            val result = createEngine(chosen).translate(request)
            cache.put(text, cacheEngineKey, "zh-CN", result)
            Result.success(result)
        } catch (e: TranslationError) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(TranslationError.Unknown(e.message ?: "未知错误", e))
        }
    }

    /** Fallback only when the primary did not respond: timeout, network error, or server 5xx (mapped to Network). */
    private fun shouldFallback(error: TranslationError): Boolean {
        return error is TranslationError.Timeout || error is TranslationError.Network
    }
}
