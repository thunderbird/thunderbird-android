package net.thunderbird.feature.account.storage.legacy

import net.thunderbird.core.preference.storage.Storage
import net.thunderbird.core.preference.storage.StorageEditor
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.AccountFolderSettings

/**
 * Stores one group of an account's settings, e.g. its folder settings.
 *
 * Unlike [StorageHandler], the settings don't carry the account they belong to, so the [AccountId] is passed in. This
 * allows splitting [net.thunderbird.core.android.account.LegacyAccount] into smaller settings objects with defaults.
 *
 * @param T The type of the settings this handler stores.
 */
interface AccountSettingsStorageHandler<T> {

    /**
     * Loads the settings of the account with the given [accountId] from the [storage].
     */
    fun load(accountId: AccountId, storage: Storage): T

    /**
     * Saves the [data] of the account with the given [accountId] using the [editor].
     */
    fun save(accountId: AccountId, data: T, editor: StorageEditor)

    /**
     * Deletes the settings of the account with the given [accountId] using the [editor].
     */
    fun delete(accountId: AccountId, editor: StorageEditor)
}

interface AccountFolderSettingsStorageHandler : AccountSettingsStorageHandler<AccountFolderSettings>
