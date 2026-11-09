package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.GeneralSettingsManager

internal class FolderSettingsUpgrader(
    private val settingsDescriptions: SettingsDescriptions = FolderSettingsDescriptions.SETTINGS,
    private val upgraders: Map<Int, SettingsUpgrader> = FolderSettingsDescriptions.UPGRADERS,
    private val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
) {
    fun upgrade(targetVersion: Int, contentVersion: Int, folder: ValidatedSettings.Folder): ValidatedSettings.Folder {
        if (contentVersion == targetVersion) {
            return folder
        }

        val upgradedSettings = SettingsUpgradeHelper.upgradeToVersion(
            targetVersion,
            contentVersion,
            upgraders,
            settingsDescriptions,
            folder.settings,
            generalSettingsManager,
            logger,
        )

        return folder.copy(settings = upgradedSettings)
    }
}
