package app.k9mail.legacy.message.controller

import android.content.Context
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.Part
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

interface MessagingListener {
    fun synchronizeMailboxStarted(accountId: AccountId?, folderId: FolderId?)
    fun synchronizeMailboxHeadersStarted(accountId: AccountId?, folderServerId: String?)
    fun synchronizeMailboxHeadersProgress(accountId: AccountId?, folderServerId: String?, completed: Int, total: Int)
    fun synchronizeMailboxHeadersFinished(
        accountId: AccountId?, folderServerId: String?, totalMessagesInMailbox: Int,
        numNewMessages: Int
    )

    fun synchronizeMailboxProgress(accountId: AccountId?, folderId: FolderId?, completed: Int, total: Int)
    fun synchronizeMailboxNewMessage(accountId: AccountId?, folderServerId: String?, message: Message?)
    fun synchronizeMailboxRemovedMessage(accountId: AccountId?, folderServerId: String?, messageServerId: String?)
    fun synchronizeMailboxFinished(accountId: AccountId?, folderId: FolderId?)
    fun synchronizeMailboxFailed(accountId: AccountId?, folderId: FolderId?, message: String?)

    fun loadMessageRemoteFinished(accountId: AccountId?, folderId: FolderId?, uid: String?)
    fun loadMessageRemoteFailed(accountId: AccountId?, folderId: FolderId?, uid: String?, t: Throwable?)

    fun checkMailStarted(context: Context?, accountId: AccountId?)
    fun checkMailFinished(context: Context?, accountId: AccountId?)

    fun folderStatusChanged(accountId: AccountId?, folderId: FolderId?)

    fun messageUidChanged(accountId: AccountId?, folderId: FolderId?, oldUid: String?, newUid: String?)

    fun loadAttachmentFinished(accountId: AccountId?, message: Message?, part: Part?)
    fun loadAttachmentFailed(accountId: AccountId?, message: Message?, part: Part?, reason: String?)

    fun remoteSearchStarted(folderId: FolderId?)
    fun remoteSearchServerQueryComplete(folderId: FolderId?, numResults: Int, maxResults: Int)
    fun remoteSearchFinished(folderId: FolderId?, numResults: Int, maxResults: Int, extraResults: MutableList<String?>?)
    fun remoteSearchFailed(folderServerId: String?, err: String?)

    fun enableProgressIndicator(enable: Boolean)

    fun updateProgress(progress: Int)
}
