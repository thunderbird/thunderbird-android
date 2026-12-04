package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.PreferenceChangePublisher
import net.thunderbird.core.preference.getPreferenceScope
import net.thunderbird.core.preference.storage.StorageEditor
import net.thunderbird.core.preference.storage.StorageProvider
import net.thunderbird.feature.account.storage.legacy.LegacyAccountStorageHandler

private const val TAG = "GeneralSettingsWriter"

internal class GeneralSettingsWriter(
    private val storageProvider: StorageProvider,
    private val generalSettingsManager: DefaultGeneralSettingsManager,
    private val changePublisher: PreferenceChangePublisher,
    private val logger: Logger,
) {
    fun write(settings: InternalSettingsMap): Boolean {
        // Convert general settings to the string representation used in preference storage
        val stringSettings = GeneralSettingsDescriptions.convert(settings, logger)

        val editor = storageProvider.createStorageEditor()

        // Use current general settings as base and overwrite with validated settings read from the import file.
        val mergedSettings = GeneralSettingsDescriptions.getGlobalSettings(storageProvider.storage).toMutableMap()
        mergedSettings.putAll(stringSettings)

        for ((key, value) in mergedSettings) {
            editor.putStringWithLogging(
                key,
                value,
                generalSettingsManager.getConfig().debugging.isDebugLoggingEnabled,
                generalSettingsManager.getConfig().debugging.isSensitiveLoggingEnabled,
                logger,
            )
        }

        return if (editor.commit()) {
            logger.verbose(tag = TAG) { "Committed general settings to the preference storage." }

            generalSettingsManager.loadSettings()
            mergedSettings.keys.forEach {
                val preferenceScope = getPreferenceScope(it)
                changePublisher.publish(scope = preferenceScope)
            }

            true
        } else {
            logger.verbose(tag = TAG) { "Failed to commit general settings to the preference storage" }
            false
        }
    }
}

/**
 * Write to a [StorageEditor] while logging what is written if debug logging is enabled.
 */
internal fun StorageEditor.putStringWithLogging(
    key: String,
    value: String?,
    isDebugLoggingEnabled: Boolean,
    isSensitiveDebugLoggingEnabled: Boolean,
    logger: Logger,
) {
    if (isDebugLoggingEnabled) {
        var outputValue = value
        if (!isSensitiveDebugLoggingEnabled &&
            (
                key.endsWith("." + LegacyAccountStorageHandler.OUTGOING_SERVER_SETTINGS_KEY) ||
                    key.endsWith("." + LegacyAccountStorageHandler.INCOMING_SERVER_SETTINGS_KEY)
                )
        ) {
            outputValue = "*sensitive*"
        }

        logger.verbose(tag = TAG) { "Setting $key=$outputValue" }
    }

    putString(key, value)
}
