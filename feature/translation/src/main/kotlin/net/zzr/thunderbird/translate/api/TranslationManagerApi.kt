package net.zzr.thunderbird.translate.api

interface TranslationManagerApi {
    /**
     * Translates with the configured primary engine (and fallback AI when the primary does not respond).
     * When [engineId] is set (user picked "更换引擎"), only that engine's own configuration is used:
     * no other engine's key, no fallback, and a cache scoped to that engine.
     */
    suspend fun translateEmailBody(
        plainText: String,
        messageStableId: String?,
        forceRefresh: Boolean = false,
        engineId: String? = null,
    ): Result<TranslationResult>

    fun getPrimaryEngineChoice(): PrimaryEngineChoice?
    fun getFallbackEngineId(): String?
    fun listEngines(): List<EngineConfig>
    fun privacyAcceptedFor(engineId: String): Boolean
    fun acceptPrivacy(engineId: String)
}
