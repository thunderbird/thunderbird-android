package app.k9mail.legacy.mailstore

import com.fsck.k9.mail.FolderType
import com.fsck.k9.mail.Header
import java.util.Date
import kotlin.jvm.Throws
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.api.FolderDetails
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.ThreadId
import net.thunderbird.feature.search.legacy.SearchConditionTreeNode

/**
 * Functions for accessing and modifying locally stored messages.
 *
 * The goal is for this to gradually replace [LocalStore]. Once complete, apps will be able to provide their own
 * storage implementation.
 */
@Suppress("TooManyFunctions")
interface MessageStore {
    /**
     * Save a remote message in this store.
     */
    fun saveRemoteMessage(folderId: FolderId, messageServerId: String, messageData: SaveMessageData)

    /**
     * Save a local message in this store.
     *
     * @param existingMessageId The message with this ID is replaced if not `null`.
     * @return The message ID of the saved message.
     */
    fun saveLocalMessage(
        folderId: FolderId,
        messageData: SaveMessageData,
        existingMessageId: MessageId? = null,
    ): MessageId

    /**
     * Copy a message to another folder.
     *
     * @return The message's ID in the destination folder.
     */
    fun copyMessage(messageId: MessageId, destinationFolderId: FolderId): MessageId

    /**
     * Copy messages to another folder.
     *
     * @return A mapping of the original message ID to the new message ID.
     */
    fun copyMessages(messageIds: Collection<MessageId>, destinationFolderId: FolderId): Map<MessageId, MessageId> {
        return messageIds
            .map { messageId ->
                messageId to copyMessage(messageId, destinationFolderId)
            }
            .toMap()
    }

    /**
     * Move a message to another folder.
     *
     * @return The message's ID in the destination folder. This will most likely be different from the
     *   messageId passed to this function.
     */
    fun moveMessage(messageId: MessageId, destinationFolderId: FolderId): MessageId

    /**
     * Move messages to another folder.
     *
     * @return A mapping of the original message ID to the new message ID.
     */
    fun moveMessages(messageIds: Collection<MessageId>, destinationFolderId: FolderId): Map<MessageId, MessageId> {
        return messageIds
            .map { messageId ->
                messageId to moveMessage(messageId, destinationFolderId)
            }
            .toMap()
    }

    /**
     * Set message flags.
     */
    fun setFlag(messageIds: Collection<MessageId>, flag: Flag, set: Boolean)

    /**
     * Set or remove a flag on a message.
     */
    fun setMessageFlag(folderId: FolderId, messageServerId: String, flag: Flag, set: Boolean)

    /**
     * Set whether a message should be considered as new.
     */
    fun setNewMessageState(folderId: FolderId, messageServerId: String, newMessage: Boolean)

    /**
     * Clear the new message state for all messages.
     */
    fun clearNewMessageState()

    /**
     * Retrieve the server ID for a given message.
     */
    fun getMessageServerId(messageId: MessageId): String?

    /**
     * Retrieve the server IDs for the given messages.
     *
     * @return A mapping of the message ID to the message server ID.
     */
    fun getMessageServerIds(messageIds: Collection<MessageId>): Map<MessageId, String>

    /**
     * Retrieve server IDs for all remote messages in the given folder.
     */
    fun getMessageServerIds(folderId: FolderId): Set<String>

    /**
     * Check if a message is present in the store.
     */
    fun isMessagePresent(folderId: FolderId, messageServerId: String): Boolean

    /**
     * Retrieve the ID of a message.
     *
     * @return The message's ID, or `null` if the message isn't in the store.
     */
    fun getMessageId(folderId: FolderId, messageServerId: String): MessageId?

    /**
     * Get the flags associated with a message.
     */
    fun getMessageFlags(folderId: FolderId, messageServerId: String): Set<Flag>

    /**
     * Retrieve server IDs and dates for all remote messages in the given folder.
     */
    fun getAllMessagesAndEffectiveDates(folderId: FolderId): Map<String, Long?>

    /**
     * Retrieve list of messages.
     */
    fun <T> getMessages(
        selection: String,
        selectionArgs: Array<String>,
        sortOrder: String,
        messageMapper: MessageMapper<out T?>,
    ): List<T>

    /**
     * Retrieve threaded list of messages.
     */
    fun <T> getThreadedMessages(
        selection: String,
        selectionArgs: Array<String>,
        sortOrder: String,
        messageMapper: MessageMapper<out T?>,
    ): List<T>

    /**
     * Retrieve list of messages in a thread.
     *
     * @param threadId The ID of the thread, derived from the root of the thread.
     */
    fun <T> getThread(threadId: ThreadId, sortOrder: String, messageMapper: MessageMapper<out T?>): List<T>

    /**
     * Retrieve the date of the oldest message in the given folder.
     */
    fun getOldestMessageDate(folderId: FolderId): Date?

    /**
     * Retrieve the header fields of a message.
     */
    fun getHeaders(folderId: FolderId, messageServerId: String): List<Header>

    /**
     * Retrieve selected header fields of a message.
     */
    fun getHeaders(folderId: FolderId, messageServerId: String, headerNames: Set<String>): List<Header>

    /**
     * Return the size of this message store in bytes.
     */
    fun getSize(): Long

    /**
     * Remove messages from the store.
     */
    fun destroyMessages(folderId: FolderId, messageServerIds: Collection<String>)

    /**
     * Create folders.
     */
    @Throws(MessagingException::class)
    fun createFolders(folders: List<CreateFolderInfo>): Set<FolderId>

    /**
     * Retrieve information about a folder.
     *
     * @param mapper A function to map the values read from the store to a domain-specific object.
     * @return The value returned by [mapper] or `null` if the folder wasn't found.
     */
    fun <T> getFolder(folderId: FolderId, mapper: FolderMapper<T>): T?

    /**
     * Retrieve information about a folder.
     *
     * @param mapper A function to map the values read from the store to a domain-specific object.
     * @return The value returned by [mapper] or `null` if the folder wasn't found.
     */
    fun <T> getFolder(folderServerId: String, mapper: FolderMapper<T>): T?

    /**
     * Retrieve folders.
     *
     * @param mapper A function to map the values read from the store to a domain-specific object.
     * @return A list of values returned by [mapper].
     */
    @Throws(MessagingException::class)
    fun <T> getFolders(excludeLocalOnly: Boolean, mapper: FolderMapper<T>): List<T>

    /**
     * Retrieve folders with their unread count.
     *
     * For the Outbox the total number of messages will be returned.
     */
    fun <T> getDisplayFolders(
        includeHiddenFolders: Boolean,
        outboxFolderId: FolderId?,
        mapper: FolderMapper<T>,
    ): List<T>

    /**
     * Find a folder with the given server ID and return its store ID.
     */
    fun getFolderId(folderServerId: String): FolderId?

    /**
     * Find a folder with the given store ID and return its server ID.
     */
    fun getFolderServerId(folderId: FolderId): String?

    /**
     * Retrieve the number of messages in a folder.
     */
    fun getMessageCount(folderId: FolderId): Int

    /**
     * Retrieve the number of unread messages in a folder.
     */
    fun getUnreadMessageCount(folderId: FolderId): Int

    /**
     * Retrieve the number of unread messages matching [conditions].
     */
    fun getUnreadMessageCount(conditions: SearchConditionTreeNode?): Int

    /**
     * Retrieve the number of starred messages matching [conditions].
     */
    fun getStarredMessageCount(conditions: SearchConditionTreeNode?): Int

    /**
     * Update a folder's name and type.
     *
     * @throws MessagingException in case it fails changing the folder in the local database.
     */
    @Throws(MessagingException::class)
    fun changeFolder(folderServerId: String, name: String, type: FolderType)

    /**
     * Update settings of a single folder.
     */
    fun updateFolderSettings(folderDetails: FolderDetails)

    /**
     * Update the "visible" setting of a folder.
     */
    fun setVisible(folderId: FolderId, visible: Boolean)

    /**
     * Update the sync setting of a folder.
     */
    fun setSyncEnabled(folderId: FolderId, enable: Boolean)

    /**
     * Update the push setting of a folder.
     */
    fun setPushEnabled(folderId: FolderId, enable: Boolean)

    /**
     * Update the notifications setting of a folder.
     */
    fun setNotificationsEnabled(folderId: FolderId, enable: Boolean)

    /**
     * Get the 'more messages' state of a folder.
     */
    fun hasMoreMessages(folderId: FolderId): MoreMessages?

    /**
     * Update the 'more messages' state of a folder.
     */
    fun setMoreMessages(folderId: FolderId, moreMessages: MoreMessages)

    /**
     * Update the time when the folder was last checked for new messages.
     */
    fun setLastChecked(folderId: FolderId, timestamp: Long)

    /**
     * Update folder status message.
     */
    fun setStatus(folderId: FolderId, status: String?)

    /**
     * Update a folder's "visible limit" value.
     */
    fun setVisibleLimit(folderId: FolderId, visibleLimit: Int)

    /**
     * Disable the push setting of all folders.
     */
    fun setPushDisabled()

    /**
     * Returns `true` if there is at least one folder with the push setting enabled.
     */
    fun hasPushEnabledFolder(): Boolean

    /**
     * Delete folders.
     */
    fun deleteFolders(folderServerIds: List<String>)

    /**
     * Retrieve a string property by name.
     *
     * For everything that doesn't fit into existing structures this message store offers a generic key/value store.
     */
    fun getExtraString(name: String): String?

    /**
     * Create or update a string property.
     */
    fun setExtraString(name: String, value: String)

    /**
     * Retrieve a number property by name.
     */
    fun getExtraNumber(name: String): Long?

    /**
     * Create or update a number property.
     */
    fun setExtraNumber(name: String, value: Long)

    /**
     * Retrieve a string property associated with the given folder.
     */
    fun getFolderExtraString(folderId: FolderId, name: String): String?

    /**
     * Create or update a string property associated with the given folder.
     */
    fun setFolderExtraString(folderId: FolderId, name: String, value: String?)

    /**
     * Retrieve a number property associated with the given folder.
     */
    fun getFolderExtraNumber(folderId: FolderId, name: String): Long?

    /**
     * Create or update a number property associated with the given folder.
     */
    fun setFolderExtraNumber(folderId: FolderId, name: String, value: Long)

    /**
     * Optimize the message store with the goal of using the minimal amount of disk space.
     */
    fun compact()
}
