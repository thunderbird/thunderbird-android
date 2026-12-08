package com.fsck.k9.controller

import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.controller.MessagingController.MessageActor
import com.fsck.k9.controller.MessagingController.MoveOrCopyFlavor
import com.fsck.k9.mailstore.LocalFolder
import com.fsck.k9.mailstore.LocalMessage
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.featureflag.FeatureFlagProvider
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "ArchiveOperations"

internal class ArchiveOperations(
    private val messagingController: MessagingController,
    private val accountManager: LegacyAccountManager,
    private val featureFlagProvider: FeatureFlagProvider,
) : KoinComponent {
    private val logger: Logger by inject()

    fun archiveThreads(messages: List<MessageReference>) {
        archiveByFolder("archiveThreads", messages) { account, folderId, messagesInFolder, archiveFolderId ->
            archiveThreads(account, folderId, messagesInFolder, archiveFolderId)
        }
    }

    fun archiveMessages(messages: List<MessageReference>) {
        archiveByFolder("archiveMessages", messages) { account, folderId, messagesInFolder, archiveFolderId ->
            archiveMessages(account, folderId, messagesInFolder, archiveFolderId)
        }
    }

    fun archiveMessage(message: MessageReference) {
        archiveMessages(listOf(message))
    }

    private fun archiveByFolder(
        description: String,
        messages: List<MessageReference>,
        action: (
            accountId: AccountId,
            folderId: FolderId,
            messagesInFolder: List<LocalMessage>,
            archiveFolderId: FolderId,
        ) -> Unit,
    ) {
        actOnMessagesGroupedByAccountAndFolder(messages) { accountId, messageFolder, messagesInFolder ->
            val sourceFolderId = messageFolder.databaseId
            val account = accountManager.findById(accountId) ?: return@actOnMessagesGroupedByAccountAndFolder
            when (val archiveFolderId = account.archiveFolderId) {
                null -> {
                    logger.verbose(tag = TAG) { "No archive folder configured for account $accountId" }
                }

                sourceFolderId -> {
                    logger.verbose(tag = TAG) { "Skipping messages already in archive folder" }
                }

                else -> {
                    messagingController.suppressMessages(accountId, messagesInFolder)
                    messagingController.putBackground(description, null) {
                        action(
                            accountId,
                            LegacyFolderIdFactory.of(sourceFolderId),
                            messagesInFolder,
                            LegacyFolderIdFactory.of(archiveFolderId),
                        )
                    }
                }
            }
        }
    }

    private fun archiveThreads(
        accountId: AccountId,
        sourceFolderId: FolderId,
        messages: List<LocalMessage>,
        archiveFolderId: FolderId,
    ) {
        val messagesInThreads = messagingController.collectMessagesInThreads(accountId, messages)
        archiveMessages(accountId, sourceFolderId, messagesInThreads, archiveFolderId)
    }

    private fun archiveMessages(
        accountId: AccountId,
        sourceFolderId: FolderId,
        messages: List<LocalMessage>,
        archiveFolderId: FolderId,
    ) {
        val operation = featureFlagProvider.provide(GeneratedFeatureFlagKey.ARCHIVE_MARKS_AS_READ)
            .whenEnabledOrNot(
                onEnabled = { MoveOrCopyFlavor.MOVE_AND_MARK_AS_READ },
                onDisabledOrUnavailable = { MoveOrCopyFlavor.MOVE },
            )
        messagingController.moveOrCopyMessageSynchronous(
            accountId,
            sourceFolderId,
            messages,
            archiveFolderId,
            operation,
        )
    }

    private fun actOnMessagesGroupedByAccountAndFolder(
        messages: List<MessageReference>,
        block: (accountId: AccountId, messageFolder: LocalFolder, messages: List<LocalMessage>) -> Unit,
    ) {
        val actor = MessageActor { accountId, messageFolder, messagesInFolder ->
            block(accountId, messageFolder, messagesInFolder)
        }

        messagingController.actOnMessagesGroupedByAccountAndFolder(messages, actor)
    }
}
