package net.zzr.thunderbird.translate.ui

import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.api.TranslationResult

/** UI states of the translation panel shown below the original message body. */
enum class TranslationPanelStatus {
    NOT_STARTED,
    NEEDS_CONFIGURATION,
    AWAITING_CONSENT,
    LOADING,
    SUCCESS,
    FAILED,
    CANCELLED,
    CACHE_HIT,
}

data class TranslationPanelState(
    val status: TranslationPanelStatus = TranslationPanelStatus.NOT_STARTED,
    val translatedText: String = "",
    val providerName: String = "",
    val model: String? = null,
    val usedFallback: Boolean = false,
    val fallbackReason: String? = null,
    val errorMessage: String? = null,
    val collapsed: Boolean = false,
    /** Engine ids whose privacy notice must be confirmed before sending. */
    val consentEngineIds: List<String> = emptyList(),
    val consentEngineNames: List<String> = emptyList(),
    /** Engine explicitly chosen via "更换引擎" for this message, null = automatic (primary + fallback). */
    val selectedEngineId: String? = null,
    /** Engines the user can switch to. */
    val engineChoices: List<EngineConfig> = emptyList(),
) {
    val visible: Boolean get() = status != TranslationPanelStatus.NOT_STARTED

    companion object {
        fun fromResult(result: TranslationResult): TranslationPanelState = TranslationPanelState(
            status = if (result.cached) TranslationPanelStatus.CACHE_HIT else TranslationPanelStatus.SUCCESS,
            translatedText = result.translatedText,
            providerName = result.providerDisplayName,
            model = result.model,
            usedFallback = result.usedFallback,
            fallbackReason = result.fallbackReason,
        )
    }
}
