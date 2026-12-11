package com.fsck.k9.ui.messageview

import java.util.concurrent.ConcurrentHashMap
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Remembers the folder last chosen when moving or copying messages, so the folder chooser in the message view can
 * scroll to it next time.
 *
 * Kept in memory only, so it resets when the app restarts.
 */
internal class LastSelectedFolderStore {
    private val folderIds = ConcurrentHashMap<AccountId, FolderId>()

    fun get(accountId: AccountId): FolderId? = folderIds[accountId]

    fun set(accountId: AccountId, folderId: FolderId) {
        folderIds[accountId] = folderId
    }
}
