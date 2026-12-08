package com.fsck.k9.ui.helper

import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.api.OutboxFolderManager

object DisplayAddressHelper {
    fun shouldShowRecipients(
        outboxFolderManager: OutboxFolderManager,
        account: LegacyAccount,
        folderId: FolderId,
    ): Boolean {
        return when (LegacyFolderIdFactory.toLegacyId(folderId)) {
            account.inboxFolderId -> false
            account.archiveFolderId -> false
            account.spamFolderId -> false
            account.trashFolderId -> false
            account.sentFolderId -> true
            account.draftsFolderId -> true
            LegacyFolderIdFactory.toLegacyId(outboxFolderManager.getOutboxFolderIdSync(account.id)) -> true
            else -> false
        }
    }
}
