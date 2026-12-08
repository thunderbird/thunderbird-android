package app.k9mail.legacy.message.controller

import android.content.Context
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.Part
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

abstract class SimpleMessagingListener : MessagingListener {
    override fun synchronizeMailboxStarted(accountId: AccountId?, folderId: FolderId?) {
    }

    override fun synchronizeMailboxHeadersStarted(accountId: AccountId?, folderServerId: String?) {
    }

    override fun synchronizeMailboxHeadersProgress(
        accountId: AccountId?,
        folderServerId: String?,
        completed: Int,
        total: Int
    ) {
    }

    override fun synchronizeMailboxHeadersFinished(
        accountId: AccountId?, folderServerId: String?, totalMessagesInMailbox: Int,
        numNewMessages: Int
    ) {
    }

    override fun synchronizeMailboxProgress(accountId: AccountId?, folderId: FolderId?, completed: Int, total: Int) {
    }

    override fun synchronizeMailboxNewMessage(accountId: AccountId?, folderServerId: String?, message: Message?) {
    }

    override fun synchronizeMailboxRemovedMessage(
        accountId: AccountId?,
        folderServerId: String?,
        messageServerId: String?
    ) {
    }

    override fun synchronizeMailboxFinished(accountId: AccountId?, folderId: FolderId?) {
    }

    override fun synchronizeMailboxFailed(accountId: AccountId?, folderId: FolderId?, message: String?) {
    }

    override fun loadMessageRemoteFinished(accountId: AccountId?, folderId: FolderId?, uid: String?) {
    }

    override fun loadMessageRemoteFailed(accountId: AccountId?, folderId: FolderId?, uid: String?, t: Throwable?) {
    }

    override fun checkMailStarted(context: Context?, accountId: AccountId?) {
    }

    override fun checkMailFinished(context: Context?, accountId: AccountId?) {
    }

    override fun folderStatusChanged(accountId: AccountId?, folderId: FolderId?) {
    }

    override fun messageUidChanged(accountId: AccountId?, folderId: FolderId?, oldUid: String?, newUid: String?) {
    }

    override fun loadAttachmentFinished(accountId: AccountId?, message: Message?, part: Part?) {
    }

    override fun loadAttachmentFailed(accountId: AccountId?, message: Message?, part: Part?, reason: String?) {
    }

    override fun remoteSearchStarted(folderId: FolderId?) {
    }

    override fun remoteSearchServerQueryComplete(folderId: FolderId?, numResults: Int, maxResults: Int) {
    }

    override fun remoteSearchFinished(
        folderId: FolderId?,
        numResults: Int,
        maxResults: Int,
        extraResults: MutableList<String?>?
    ) {
    }

    override fun remoteSearchFailed(folderServerId: String?, err: String?) {
    }

    override fun enableProgressIndicator(enable: Boolean) {
    }

    override fun updateProgress(progress: Int) {
    }
}
