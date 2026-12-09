package com.fsck.k9.preferences

import com.fsck.k9.preferences.Settings.SettingsDescription
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.GeneralSettingsManager

private const val TAG = "SettingsUpgradeHelper"

internal object SettingsUpgradeHelper {
    /**
     * Upgrade settings using the settings structure and/or special upgrade code.
     *
     * @param version
     *   The content version of the settings in `settings`.
     * @param upgraders
     *   A map of [SettingsUpgrader]s for nontrivial settings upgrades.
     * @param settingsDescriptions
     *   The structure describing the different settings, possibly containing multiple versions.
     * @param settings
     *   The validated settings as returned by [Settings.validate].
     *
     * @return The upgraded settings.
     */
    @JvmStatic
    fun upgrade(
        version: Int,
        upgraders: Map<Int, SettingsUpgrader>,
        settingsDescriptions: SettingsDescriptions,
        settings: Map<String, Any?>,
        generalSettingsManager: GeneralSettingsManager,
        logger: Logger,
    ): Map<String, Any?> {
        return upgradeToVersion(
            Settings.VERSION,
            version,
            upgraders,
            settingsDescriptions,
            settings,
            generalSettingsManager,
            logger,
        )
    }

    fun upgradeToVersion(
        targetVersion: Int,
        version: Int,
        upgraders: Map<Int, SettingsUpgrader>,
        settingsDescriptions: SettingsDescriptions,
        settings: Map<String, Any?>,
        generalSettingsManager: GeneralSettingsManager,
        logger: Logger,
    ): Map<String, Any?> {
        val upgradedSettings = settings.toMutableMap()

        for (toVersion in version + 1..targetVersion) {
            upgraders[toVersion]?.upgrade(upgradedSettings)

            upgradeSettingsGeneric(settingsDescriptions, upgradedSettings, toVersion, generalSettingsManager, logger)
        }

        return upgradedSettings
    }

    private fun upgradeSettingsGeneric(
        settingsDescriptions: SettingsDescriptions,
        mutableSettings: MutableMap<String, Any?>,
        toVersion: Int,
        generalSettingsManager: GeneralSettingsManager,
        logger: Logger,
    ) {
        for ((settingName, versionedSettingsDescriptions) in settingsDescriptions) {
            val isNewlyAddedSetting = versionedSettingsDescriptions.firstKey() == toVersion
            if (isNewlyAddedSetting) {
                val wasHandledByCustomUpgrader = mutableSettings.containsKey(settingName)
                if (wasHandledByCustomUpgrader) {
                    continue
                }

                val settingDescription = versionedSettingsDescriptions[toVersion]
                    ?: throw AssertionError("First version of a setting must be non-null!")

                upgradeSettingInsertDefault(
                    mutableSettings,
                    settingName,
                    settingDescription,
                    generalSettingsManager,
                    logger,
                )
            }

            val highestVersion = versionedSettingsDescriptions.lastKey()
            val isRemovedSetting = highestVersion == toVersion &&
                versionedSettingsDescriptions[highestVersion] == null

            if (isRemovedSetting) {
                mutableSettings.remove(settingName)
                logger.verbose(tag = TAG) { "Removed setting '$settingName'" }
            }
        }
    }

    private fun <T> upgradeSettingInsertDefault(
        mutableSettings: MutableMap<String, Any?>,
        settingName: String,
        settingDescription: SettingsDescription<T>,
        generalSettingsManager: GeneralSettingsManager,
        logger: Logger,
    ) {
        val defaultValue = settingDescription.getDefaultValue()
        mutableSettings[settingName] = defaultValue

        if (generalSettingsManager.getConfig().debugging.isDebugLoggingEnabled) {
            val prettyValue = settingDescription.toPrettyString(defaultValue)
            logger.verbose(tag = TAG) { "Added new setting '$settingName' with default value '$prettyValue'" }
        }
    }
}
