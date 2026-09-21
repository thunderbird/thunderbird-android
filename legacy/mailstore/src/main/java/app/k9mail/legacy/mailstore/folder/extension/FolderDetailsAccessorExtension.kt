package app.k9mail.legacy.mailstore.folder.extension

import app.k9mail.legacy.mailstore.FolderDetailsAccessor
import app.k9mail.legacy.mailstore.FolderTypeMapper
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

internal fun FolderDetailsAccessor.getFolderType(account: LegacyAccount, outboxFolderId: FolderId): FolderType =
    if (LegacyFolderIdFactory.of(id) == outboxFolderId) {
        FolderType.OUTBOX
    } else {
        FolderTypeMapper.folderTypeOf(account, id)
    }
