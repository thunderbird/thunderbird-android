package app.k9mail.legacy.mailstore

import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

object FolderTypeMapper {

    fun folderTypeOf(account: LegacyAccount, folderId: FolderId): FolderType =
        when (LegacyFolderIdFactory.toLegacyId(folderId)) {
            account.inboxFolderId -> FolderType.INBOX
            account.sentFolderId -> FolderType.SENT
            account.trashFolderId -> FolderType.TRASH
            account.draftsFolderId -> FolderType.DRAFTS
            account.archiveFolderId -> FolderType.ARCHIVE
            account.spamFolderId -> FolderType.SPAM
            else -> FolderType.REGULAR
        }
}
