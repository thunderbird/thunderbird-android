package com.fsck.k9.preferences

import com.fsck.k9.preferences.Settings.InvalidSettingValueException
import net.thunderbird.components.core.logging.Logger

internal class IdentitySettingsValidator(private val logger: Logger) {
    fun validate(contentVersion: Int, identity: SettingsFile.Identity): ValidatedSettings.Identity {
        if (!IdentitySettingsDescriptions.isEmailAddressValid(identity.email)) {
            throw InvalidSettingValueException("Invalid email address: " + identity.email)
        }

        val validatedSettings = IdentitySettingsDescriptions.validate(
            contentVersion,
            identity.settings.orEmpty(),
            true,
            logger,
        )

        return ValidatedSettings.Identity(
            name = identity.name.orEmpty(),
            email = identity.email!!,
            description = identity.description,
            settings = validatedSettings,
        )
    }
}
