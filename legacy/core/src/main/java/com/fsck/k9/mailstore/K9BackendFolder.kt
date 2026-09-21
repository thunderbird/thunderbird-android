package com.fsck.k9.mailstore

import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import app.k9mail.legacy.mailstore.MessageStore
import com.fsck.k9.backend.api.BackendFolder
import com.fsck.k9.backend.api.BackendFolder.MoreMessages
import com.fsck.k9.mail.MessageDownloadState
import java.util.Date
import net.thunderbird.core.common.mail.Flag
import app.k9mail.legacy.mailstore.MoreMessages as StoreMoreMessages
import com.fsck.k9.mail.Message as LegacyMessage

class K9BackendFolder(
    private val messageStore: MessageStore,
    private val saveMessageDataCreator: SaveMessageDataCreator,
    folderServerId: String,
) : BackendFolder {
    private val databaseId: String
    private val folderId: Long
    override val name: String
    override val visibleLimit: Int

    init {
        data class Init(val folderId: Long, val name: String, val visibleLimit: Int)

        val init = messageStore.getFolder(folderServerId) { folder ->
            Init(
                folderId = folder.id,
                name = folder.name,
                visibleLimit = folder.visibleLimit,
            )
        } ?: error("Couldn't find folder $folderServerId")

        databaseId = init.folderId.toString()
        folderId = init.folderId
        name = init.name
        visibleLimit = init.visibleLimit
    }

    override fun getMessageServerIds(): Set<String> {
        return messageStore.getMessageServerIds(LegacyFolderIdFactory.of(folderId))
    }

    override fun getAllMessagesAndEffectiveDates(): Map<String, Long?> {
        return messageStore.getAllMessagesAndEffectiveDates(LegacyFolderIdFactory.of(folderId))
    }

    override fun destroyMessages(messageServerIds: List<String>) {
        messageStore.destroyMessages(LegacyFolderIdFactory.of(folderId), messageServerIds)
    }

    override fun clearAllMessages() {
        val messageServerIds = messageStore.getMessageServerIds(LegacyFolderIdFactory.of(folderId))
        messageStore.destroyMessages(LegacyFolderIdFactory.of(folderId), messageServerIds)
    }

    override fun getMoreMessages(): MoreMessages {
        return messageStore.getFolder(LegacyFolderIdFactory.of(folderId)) { folder ->
            folder.moreMessages.toMoreMessages()
        } ?: MoreMessages.UNKNOWN
    }

    override fun setMoreMessages(moreMessages: MoreMessages) {
        messageStore.setMoreMessages(LegacyFolderIdFactory.of(folderId), moreMessages.toStoreMoreMessages())
    }

    override fun setLastChecked(timestamp: Long) {
        messageStore.setLastChecked(LegacyFolderIdFactory.of(folderId), timestamp)
    }

    override fun setStatus(status: String?) {
        messageStore.setStatus(LegacyFolderIdFactory.of(folderId), status)
    }

    override fun isMessagePresent(messageServerId: String): Boolean {
        return messageStore.isMessagePresent(LegacyFolderIdFactory.of(folderId), messageServerId)
    }

    override fun getMessageFlags(messageServerId: String): Set<Flag> {
        return messageStore.getMessageFlags(LegacyFolderIdFactory.of(folderId), messageServerId)
    }

    override fun setMessageFlag(messageServerId: String, flag: Flag, value: Boolean) {
        messageStore.setMessageFlag(LegacyFolderIdFactory.of(folderId), messageServerId, flag, value)
    }

    override suspend fun saveMessage(message: LegacyMessage, downloadState: MessageDownloadState) {
        requireMessageServerId(message)

        val messageData = saveMessageDataCreator.createSaveMessageData(message, downloadState)
        messageStore.saveRemoteMessage(LegacyFolderIdFactory.of(folderId), message.uid, messageData)
    }

    override fun getOldestMessageDate(): Date? {
        return messageStore.getOldestMessageDate(LegacyFolderIdFactory.of(folderId))
    }

    override fun getFolderExtraString(name: String): String? {
        return messageStore.getFolderExtraString(LegacyFolderIdFactory.of(folderId), name)
    }

    override fun setFolderExtraString(name: String, value: String?) {
        messageStore.setFolderExtraString(LegacyFolderIdFactory.of(folderId), name, value)
    }

    override fun getFolderExtraNumber(name: String): Long? {
        return messageStore.getFolderExtraNumber(LegacyFolderIdFactory.of(folderId), name)
    }

    override fun setFolderExtraNumber(name: String, value: Long) {
        messageStore.setFolderExtraNumber(LegacyFolderIdFactory.of(folderId), name, value)
    }

    private fun StoreMoreMessages.toMoreMessages(): MoreMessages = when (this) {
        StoreMoreMessages.UNKNOWN -> MoreMessages.UNKNOWN
        StoreMoreMessages.FALSE -> MoreMessages.FALSE
        StoreMoreMessages.TRUE -> MoreMessages.TRUE
    }

    private fun MoreMessages.toStoreMoreMessages(): StoreMoreMessages = when (this) {
        MoreMessages.UNKNOWN -> StoreMoreMessages.UNKNOWN
        MoreMessages.FALSE -> StoreMoreMessages.FALSE
        MoreMessages.TRUE -> StoreMoreMessages.TRUE
    }

    private fun requireMessageServerId(message: LegacyMessage) {
        if (message.uid.isNullOrEmpty()) {
            error("Message requires a server ID to be set")
        }
    }
}
