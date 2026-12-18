package net.thunderbird.feature.mail.folder

/**
 * The folder settings of an account.
 *
 * @property unified Which of the account's special folders are part of the unified folders.
 */
public data class AccountFolderSettings(
    val unified: UnifiedFolderSettings = UnifiedFolderSettings(),
)
