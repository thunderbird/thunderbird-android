package net.thunderbird.feature.account.storage.legacy

import net.thunderbird.core.preference.storage.Storage
import net.thunderbird.core.preference.storage.StorageEditor
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.AccountFolderSettings
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.UnifiedFolderSettings

class LegacyAccountFolderSettingsStorageHandler : AccountFolderSettingsStorageHandler {

    override fun load(accountId: AccountId, storage: Storage): AccountFolderSettings {
        val keyGen = AccountKeyGenerator(accountId)

        val excludedRoles = UNIFIED_FOLDER_ROLE_KEYS
            .filterValues { key -> !storage.getBoolean(keyGen.create(key), DEFAULT_UNIFIED_FOLDERS_INCLUDED) }
            .keys

        return AccountFolderSettings(
            unified = UnifiedFolderSettings(
                isAccountIncluded = storage.getBoolean(
                    keyGen.create(KEY_UNIFIED_FOLDERS_INCLUDED),
                    DEFAULT_UNIFIED_FOLDERS_INCLUDED,
                ),
                excludedRoles = excludedRoles,
            ),
        )
    }

    override fun save(accountId: AccountId, data: AccountFolderSettings, editor: StorageEditor) {
        val keyGen = AccountKeyGenerator(accountId)

        editor.putBoolean(keyGen.create(KEY_UNIFIED_FOLDERS_INCLUDED), data.unified.isAccountIncluded)
        for ((role, key) in UNIFIED_FOLDER_ROLE_KEYS) {
            editor.putBoolean(keyGen.create(key), role !in data.unified.excludedRoles)
        }
    }

    override fun delete(accountId: AccountId, editor: StorageEditor) {
        val keyGen = AccountKeyGenerator(accountId)

        editor.remove(keyGen.create(KEY_UNIFIED_FOLDERS_INCLUDED))
        for (key in UNIFIED_FOLDER_ROLE_KEYS.values) {
            editor.remove(keyGen.create(key))
        }
    }

    companion object {
        const val DEFAULT_UNIFIED_FOLDERS_INCLUDED = true

        const val KEY_UNIFIED_FOLDERS_INCLUDED = "unifiedFoldersIncluded"
        const val KEY_UNIFIED_FOLDERS_INBOX = "unifiedFoldersInbox"
        const val KEY_UNIFIED_FOLDERS_DRAFTS = "unifiedFoldersDrafts"
        const val KEY_UNIFIED_FOLDERS_SENT = "unifiedFoldersSent"
        const val KEY_UNIFIED_FOLDERS_ARCHIVE = "unifiedFoldersArchive"
        const val KEY_UNIFIED_FOLDERS_SPAM = "unifiedFoldersSpam"
        const val KEY_UNIFIED_FOLDERS_TRASH = "unifiedFoldersTrash"

        /**
         * The keys of the roles that can be left out of the unified folders. The outbox is always included.
         */
        val UNIFIED_FOLDER_ROLE_KEYS: Map<FolderRole, String> = mapOf(
            FolderRole.INBOX to KEY_UNIFIED_FOLDERS_INBOX,
            FolderRole.DRAFTS to KEY_UNIFIED_FOLDERS_DRAFTS,
            FolderRole.SENT to KEY_UNIFIED_FOLDERS_SENT,
            FolderRole.ARCHIVE to KEY_UNIFIED_FOLDERS_ARCHIVE,
            FolderRole.SPAM to KEY_UNIFIED_FOLDERS_SPAM,
            FolderRole.TRASH to KEY_UNIFIED_FOLDERS_TRASH,
        )
    }
}
