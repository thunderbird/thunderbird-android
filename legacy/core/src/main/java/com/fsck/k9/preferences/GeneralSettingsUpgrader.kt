package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger

internal class GeneralSettingsUpgrader(private val logger: Logger) {
    fun upgrade(contentVersion: Int, internalSettings: InternalSettingsMap): InternalSettingsMap {
        if (contentVersion == Settings.VERSION) {
            return internalSettings
        }

        return GeneralSettingsDescriptions.upgrade(contentVersion, internalSettings, logger)
    }
}
