package app.k9mail.legacy.message.controller

import android.content.Context
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.Part
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Receives progress and results of the operations run by the messaging controller.
 *
 * Callbacks are invoked on the controller's background threads. Extend [SimpleMessagingListener] to implement only
 * the callbacks of interest.
 */
@Suppress("TooManyFunctions")
interface MessagingListener {
    /**
     * Called when the synchronization of a folder was started.
     */
    fun synchronizeMailboxStarted(accountId: AccountId, folderId: FolderId)

    /**
     * Called when downloading the message headers of a folder was started.
     *
     * @param folderServerId The server ID of the folder, not its [FolderId].
     */
    fun synchronizeMailboxHeadersStarted(accountId: AccountId, folderServerId: String)

    /**
     * Called while the message headers of a folder are downloaded.
     *
     * @param folderServerId The server ID of the folder, not its [FolderId].
     * @param completed The number of headers downloaded so far.
     * @param total The number of headers to download.
     */
    fun synchronizeMailboxHeadersProgress(accountId: AccountId, folderServerId: String, completed: Int, total: Int)

    /**
     * Called when downloading the message headers of a folder has finished.
     *
     * @param folderServerId The server ID of the folder, not its [FolderId].
     * @param totalMessagesInMailbox The number of messages in the folder.
     * @param numNewMessages The number of messages that are new.
     */
    fun synchronizeMailboxHeadersFinished(
        accountId: AccountId,
        folderServerId: String,
        totalMessagesInMailbox: Int,
        numNewMessages: Int,
    )

    /**
     * Called while a folder is synchronized, and while the messages in the Outbox are sent.
     *
     * @param completed The number of messages processed so far.
     * @param total The number of messages to process.
     */
    fun synchronizeMailboxProgress(accountId: AccountId, folderId: FolderId, completed: Int, total: Int)

    /**
     * Called when the synchronization of a folder found a new message that is unread.
     *
     * @param folderServerId The server ID of the folder, not its [FolderId].
     */
    fun synchronizeMailboxNewMessage(accountId: AccountId, folderServerId: String, message: Message)

    /**
     * Called when the synchronization of a folder removed a message.
     *
     * @param folderServerId The server ID of the folder, not its [FolderId].
     * @param messageServerId The server ID of the removed message.
     */
    fun synchronizeMailboxRemovedMessage(accountId: AccountId, folderServerId: String, messageServerId: String)

    /**
     * Called when the synchronization of a folder has finished successfully.
     */
    fun synchronizeMailboxFinished(accountId: AccountId, folderId: FolderId)

    /**
     * Called when the synchronization of a folder, or sending a message from the Outbox, has failed.
     *
     * @param message The message of the root cause, or `null` if the failure has none.
     */
    fun synchronizeMailboxFailed(accountId: AccountId, folderId: FolderId, message: String?)

    /**
     * Called when a message was downloaded from the server.
     *
     * @param uid The server ID of the message.
     */
    fun loadMessageRemoteFinished(accountId: AccountId, folderId: FolderId, uid: String)

    /**
     * Called when downloading a message from the server has failed.
     *
     * @param uid The server ID of the message.
     * @param t The failure.
     */
    fun loadMessageRemoteFailed(accountId: AccountId, folderId: FolderId, uid: String, t: Throwable)

    /**
     * Called when a mail check was started.
     *
     * @param context The context the controller was created with, if any.
     * @param accountId The account that is checked, or `null` when all accounts are checked.
     */
    fun checkMailStarted(context: Context?, accountId: AccountId?)

    /**
     * Called when a mail check has finished.
     *
     * @param context The context the controller was created with, if any.
     * @param accountId The account that was checked, or `null` when all accounts were checked.
     */
    fun checkMailFinished(context: Context?, accountId: AccountId?)

    /**
     * Called when the content of a folder has changed, for example after messages were moved, deleted or flagged.
     */
    fun folderStatusChanged(accountId: AccountId, folderId: FolderId)

    /**
     * Called when a message got a new server ID, for example after it was uploaded to the server.
     *
     * @param oldUid The previous server ID of the message, or `null` if it is not known.
     * @param newUid The new server ID of the message.
     */
    fun messageUidChanged(accountId: AccountId, folderId: FolderId, oldUid: String?, newUid: String)

    /**
     * Called when an attachment was downloaded.
     */
    fun loadAttachmentFinished(accountId: AccountId, message: Message, part: Part)

    /**
     * Called when downloading an attachment has failed.
     *
     * @param reason The message of the failure, or `null` if it has none.
     */
    fun loadAttachmentFailed(accountId: AccountId, message: Message, part: Part, reason: String?)

    /**
     * Called when a search on the server was started.
     */
    fun remoteSearchStarted(folderId: FolderId)

    /**
     * Called when the server has answered a search, before the found messages are downloaded.
     *
     * @param numResults The number of found messages that are not downloaded yet.
     * @param maxResults The account's limit for search results; `0` means no limit.
     */
    fun remoteSearchServerQueryComplete(folderId: FolderId, numResults: Int, maxResults: Int)

    /**
     * Called when a search on the server has ended, whether it succeeded or not.
     *
     * @param numResults Not meaningful: callers pass `0`.
     * @param maxResults The account's limit for search results; `0` means no limit.
     * @param extraResults The server IDs of found messages beyond [maxResults] that were not downloaded, or `null`
     * when the search was cancelled.
     */
    fun remoteSearchFinished(folderId: FolderId, numResults: Int, maxResults: Int, extraResults: List<String>?)

    /**
     * Called when a search on the server has failed.
     *
     * @param folderServerId The server ID of the searched folder. The controller passes `null`.
     * @param err The message of the failure, or `null` if it has none.
     */
    fun remoteSearchFailed(folderServerId: String?, err: String?)

    /**
     * Called to show or hide a progress indicator while search results are loaded.
     */
    fun enableProgressIndicator(enable: Boolean)

    /**
     * Called repeatedly while an attachment is downloaded.
     *
     * @param progress The number of bytes received so far.
     */
    fun updateProgress(progress: Int)
}
