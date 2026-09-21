package app.k9mail.legacy.mailstore.domain

import app.k9mail.legacy.mailstore.MessageStoreManager
import com.fsck.k9.mail.FolderType
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class GetFolderIdsForTypeUseCase(
    private val messageStoreManager: MessageStoreManager,
) {
    operator fun invoke(
        accountUuid: AccountId,
        folderType: FolderType,
    ): List<FolderId?> {
        return messageStoreManager.getMessageStore(accountUuid)
            .getFolders(true) { folderDetails ->
                if (folderDetails.type == folderType) {
                    LegacyFolderIdFactory.of(folderDetails.id)
                } else {
                    null
                }
            }
    }
}
