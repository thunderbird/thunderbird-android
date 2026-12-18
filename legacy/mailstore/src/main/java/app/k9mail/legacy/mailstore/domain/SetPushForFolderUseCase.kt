package app.k9mail.legacy.mailstore.domain

import app.k9mail.legacy.mailstore.MessageStoreManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

class SetPushForFolderUseCase(
    private val messageStoreManager: MessageStoreManager,
) {
    operator fun invoke(accountUuid: AccountId, folderId: FolderId, enabled: Boolean) {
        messageStoreManager.getMessageStore(accountUuid).setPushEnabled(folderId, enabled)
    }
}
