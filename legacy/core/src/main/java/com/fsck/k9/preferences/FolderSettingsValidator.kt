package com.fsck.k9.preferences

import net.thunderbird.components.core.logging.Logger

internal class FolderSettingsValidator(private val logger: Logger) {
    fun validate(contentVersion: Int, folder: SettingsFile.Folder): ValidatedSettings.Folder {
        val settings = folder.settings!!
        val folderName = folder.name!!

        val validatedSettings = FolderSettingsDescriptions.validate(contentVersion, settings, true, logger)

        return ValidatedSettings.Folder(
            name = folderName,
            settings = validatedSettings,
        )
    }
}
