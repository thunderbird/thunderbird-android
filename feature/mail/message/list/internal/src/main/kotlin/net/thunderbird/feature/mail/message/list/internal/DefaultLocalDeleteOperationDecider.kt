package net.thunderbird.feature.mail.message.list.internal

import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.message.list.LocalDeleteOperationDecider

internal class DefaultLocalDeleteOperationDecider(
    private val accountManager: LegacyAccountManager,
) : LocalDeleteOperationDecider {
    override fun isDeleteImmediately(
        accountId: AccountId,
        folderId: FolderId,
    ): Boolean {
        val account = accountManager.findById(accountId) ?: error("Account not found $accountId")

        // If there's no trash folder configured, all messages are deleted immediately.
        if (!account.hasTrashFolder()) {
            return true
        }

        // Deleting messages from the trash folder will delete them immediately.
        val isTrashFolder = folderId == account.trashFolderId?.let(LegacyFolderIdFactory::of)

        // Messages deleted from the spam folder are deleted immediately.
        val isSpamFolder = folderId == account.spamFolderId?.let(LegacyFolderIdFactory::of)

        return isTrashFolder || isSpamFolder
    }
}
