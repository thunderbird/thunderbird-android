package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger

internal class GeneralSettingsValidator(private val logger: Logger) {
    fun validate(contentVersion: Int, settings: SettingsMap): InternalSettingsMap {
        return GeneralSettingsDescriptions.validate(contentVersion, settings, logger)
    }
}
