package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.GeneralSettingsManager

internal class ServerSettingsUpgrader(
    private val settingsDescriptions: SettingsDescriptions = ServerSettingsDescriptions.SETTINGS,
    private val upgraders: Map<Int, SettingsUpgrader> = ServerSettingsDescriptions.UPGRADERS,
    private val generalSettingsManager: GeneralSettingsManager,
    private val logger: Logger,
) {
    fun upgrade(targetVersion: Int, contentVersion: Int, server: ValidatedSettings.Server): ValidatedSettings.Server {
        if (contentVersion == targetVersion) {
            return server
        }

        val upgradedSettings = SettingsUpgradeHelper.upgradeToVersion(
            targetVersion,
            contentVersion,
            upgraders,
            settingsDescriptions,
            server.settings,
            generalSettingsManager,
            logger,
        )

        return server.copy(settings = upgradedSettings)
    }
}
