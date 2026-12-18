package app.k9mail.legacy.message.controller

import android.content.Context
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.Part
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

@Suppress("TooManyFunctions")
abstract class SimpleMessagingListener : MessagingListener {
    override fun synchronizeMailboxStarted(accountId: AccountId, folderId: FolderId) = Unit

    override fun synchronizeMailboxHeadersStarted(accountId: AccountId, folderServerId: String) = Unit

    override fun synchronizeMailboxHeadersProgress(
        accountId: AccountId,
        folderServerId: String,
        completed: Int,
        total: Int
    ) = Unit

    override fun synchronizeMailboxHeadersFinished(
        accountId: AccountId, folderServerId: String, totalMessagesInMailbox: Int,
        numNewMessages: Int
    ) = Unit

    override fun synchronizeMailboxProgress(accountId: AccountId, folderId: FolderId, completed: Int, total: Int) = Unit

    override fun synchronizeMailboxNewMessage(accountId: AccountId, folderServerId: String, message: Message) = Unit

    override fun synchronizeMailboxRemovedMessage(
        accountId: AccountId,
        folderServerId: String,
        messageServerId: String
    ) = Unit

    override fun synchronizeMailboxFinished(accountId: AccountId, folderId: FolderId) = Unit

    override fun synchronizeMailboxFailed(accountId: AccountId, folderId: FolderId, message: String?) = Unit

    override fun loadMessageRemoteFinished(accountId: AccountId, folderId: FolderId, uid: String) = Unit

    override fun loadMessageRemoteFailed(accountId: AccountId, folderId: FolderId, uid: String, t: Throwable) = Unit

    override fun checkMailStarted(context: Context?, accountId: AccountId?) = Unit

    override fun checkMailFinished(context: Context?, accountId: AccountId?) = Unit

    override fun folderStatusChanged(accountId: AccountId, folderId: FolderId) = Unit

    override fun messageUidChanged(accountId: AccountId, folderId: FolderId, oldUid: String?, newUid: String) = Unit

    override fun loadAttachmentFinished(accountId: AccountId, message: Message, part: Part) = Unit

    override fun loadAttachmentFailed(accountId: AccountId, message: Message, part: Part, reason: String?) = Unit

    override fun remoteSearchStarted(folderId: FolderId)  = Unit

    override fun remoteSearchServerQueryComplete(folderId: FolderId, numResults: Int, maxResults: Int) = Unit

    override fun remoteSearchFinished(
        folderId: FolderId,
        numResults: Int,
        maxResults: Int,
        extraResults: List<String>?
    ) = Unit

    override fun remoteSearchFailed(folderServerId: String?, err: String?) = Unit

    override fun enableProgressIndicator(enable: Boolean) = Unit

    override fun updateProgress(progress: Int) = Unit
}
