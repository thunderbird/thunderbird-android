package com.fsck.k9.controller

import app.k9mail.legacy.mailstore.MessageStoreManager
import app.k9mail.legacy.mailstore.SaveMessageData
import com.fsck.k9.backend.api.Backend
import com.fsck.k9.controller.MessagingControllerCommands.PendingAppend
import com.fsck.k9.controller.MessagingControllerCommands.PendingReplace
import com.fsck.k9.mail.FetchProfile
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.MessageDownloadState
import com.fsck.k9.mailstore.LocalFolder
import com.fsck.k9.mailstore.LocalMessage
import com.fsck.k9.mailstore.SaveMessageDataCreator
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.list.LocalMessageUidPrefixProvider
import org.jetbrains.annotations.NotNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "DraftOperations"

internal class DraftOperations(
    private val messagingController: @NotNull MessagingController,
    private val messageStoreManager: @NotNull MessageStoreManager,
    private val saveMessageDataCreator: SaveMessageDataCreator,
    private val localMessageUidPrefixProvider: LocalMessageUidPrefixProvider,
    private val accountManager: LegacyAccountManager,
) : KoinComponent {
    private val logger: Logger by inject()


    fun saveDraft(
        accountId: AccountId,
        message: Message,
        existingDraftId: Long?,
        plaintextSubject: String?,
    ): Long? {
        val account = accountManager.findById(accountId) ?: return null
        return try {
            val draftsFolderId = account.draftsFolderId
                ?: error("No Drafts folder configured")

            val messageId = if (messagingController.supportsUpload(accountId)) {
                saveAndUploadDraft(accountId, message, draftsFolderId, existingDraftId, plaintextSubject)
            } else {
                saveDraftLocally(accountId, message, draftsFolderId, existingDraftId, plaintextSubject)
            }

            messageId
        } catch (e: MessagingException) {
            logger.error(tag = TAG, throwable = e) { "Unable to save message as draft." }
            null
        }
    }

    private fun saveAndUploadDraft(
        accountId: AccountId,
        message: Message,
        folderId: FolderId,
        existingDraftId: Long?,
        subject: String?,
    ): Long {
        val messageStore = messageStoreManager.getMessageStore(accountId)

        val messageId = messageStore.saveLocalMessage(
            folderId = folderId,
            messageData = message.toSaveMessageData(subject),
        )

        val previousDraftMessage = existingDraftId?.let {
            val localStore = messagingController.getLocalStoreOrThrow(accountId)
            val localFolder = localStore.getFolder(folderId)
            localFolder.open()

            localFolder.getMessage(LegacyMessageIdFactory.of(existingDraftId))
        }

        if (previousDraftMessage != null) {
            previousDraftMessage.delete()

            val deleteMessageId = previousDraftMessage.databaseId
            val command = PendingReplace.create(folderId, messageId.toLegacyId(), deleteMessageId)
            messagingController.queuePendingCommand(accountId, command)
        } else {
            val fakeMessageServerId = messageStore.getMessageServerId(messageId)
            if (fakeMessageServerId != null) {
                val command = PendingAppend.create(folderId, fakeMessageServerId)
                messagingController.queuePendingCommand(accountId, command)
            }
        }

        messagingController.processPendingCommands(accountId)

        return messageId.toLegacyId()
    }

    private fun saveDraftLocally(
        accountId: AccountId,
        message: Message,
        folderId: FolderId,
        existingDraftId: Long?,
        plaintextSubject: String?,
    ): Long {
        val messageStore = messageStoreManager.getMessageStore(accountId)
        val messageData = message.toSaveMessageData(plaintextSubject)

        return messageStore.saveLocalMessage(folderId, messageData, existingDraftId?.let(LegacyMessageIdFactory::of))
            .toLegacyId()
    }

    fun processPendingReplace(command: PendingReplace, accountId: AccountId) {
        val localStore = messagingController.getLocalStoreOrThrow(accountId)
        val localFolder = localStore.getFolder(command.folderId)
        localFolder.open()

        val backend = messagingController.getBackend(accountId)

        val uploadMessageId = LegacyMessageIdFactory.of(command.uploadMessageId)
        val localMessage = localFolder.getMessage(uploadMessageId)
        if (localMessage == null) {
            logger.warn(tag = TAG) { "Couldn't find local copy of message to upload [ID: $uploadMessageId]" }
            return
        } else if (!localMessage.uid.startsWith(localMessageUidPrefixProvider.get())) {
            logger.info(tag = TAG) {
                "Message [ID: $uploadMessageId] to be uploaded already has a server ID set. Skipping upload."
            }
        } else {
            uploadMessage(backend, accountId, localFolder, localMessage)
        }

        deleteMessage(backend, localFolder, LegacyMessageIdFactory.of(command.deleteMessageId))
    }

    private fun uploadMessage(
        backend: Backend,
        accountId: AccountId,
        localFolder: LocalFolder,
        localMessage: LocalMessage,
    ) {
        val folderServerId = localFolder.serverId
        logger.debug(tag = TAG) {
            "Uploading message [ID: ${localMessage.id}] to remote folder '$folderServerId'"
        }

        val fetchProfile = FetchProfile().apply {
            add(FetchProfile.Item.BODY)
        }
        localFolder.fetch(listOf(localMessage), fetchProfile, null)

        val messageServerId = backend.uploadMessage(folderServerId, localMessage)

        if (messageServerId == null) {
            logger.warn(tag = TAG) {
                "Failed to get a server ID for the uploaded message. " +
                    "Removing local copy [ID: ${localMessage.id}]"
            }
            localMessage.destroy()
        } else {
            val oldUid = localMessage.uid

            localMessage.uid = messageServerId
            localFolder.changeUid(localMessage)

            for (listener in messagingController.listeners) {
                listener.messageUidChanged(
                    accountId,
                    localFolder.folderId,
                    oldUid,
                    localMessage.uid,
                )
            }
        }
    }

    private fun deleteMessage(backend: Backend, localFolder: LocalFolder, messageId: MessageId) {
        val messageServerId = localFolder.getMessageUidById(messageId) ?: run {
            logger.info(tag = TAG) {
                "Couldn't find local copy of message [ID: $messageId] to be deleted. Skipping delete."
            }
            return
        }

        val messageServerIds = listOf(messageServerId)
        val folderServerId = localFolder.serverId
        backend.deleteMessages(folderServerId, messageServerIds)

        messagingController.destroyPlaceholderMessages(localFolder, messageServerIds)
    }

    private fun Message.toSaveMessageData(subject: String?): SaveMessageData {
        return saveMessageDataCreator.createSaveMessageData(this, MessageDownloadState.FULL, subject)
    }

    private fun MessageId.toLegacyId(): Long {
        require(LegacyMessageIdFactory.isLegacy(this)) { "Message ID is not backed by legacy storage" }
        return LegacyMessageIdFactory.toLegacyId(this)
    }
}
