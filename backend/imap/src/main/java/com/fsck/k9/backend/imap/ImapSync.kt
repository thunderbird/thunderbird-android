package com.fsck.k9.backend.imap

import com.fsck.k9.backend.api.BackendFolder
import com.fsck.k9.backend.api.BackendFolder.MoreMessages
import com.fsck.k9.backend.api.BackendStorage
import com.fsck.k9.backend.api.SyncConfig
import com.fsck.k9.backend.api.SyncConfig.ExpungePolicy
import com.fsck.k9.backend.api.SyncListener
import com.fsck.k9.mail.AuthenticationFailedException
import com.fsck.k9.mail.BodyFactory
import com.fsck.k9.mail.DefaultBodyFactory
import com.fsck.k9.mail.FetchProfile
import com.fsck.k9.mail.MessageDownloadState
import com.fsck.k9.mail.internet.MessageExtractor
import com.fsck.k9.mail.store.imap.FetchListener
import com.fsck.k9.mail.store.imap.ImapFolder
import com.fsck.k9.mail.store.imap.ImapMessage
import com.fsck.k9.mail.store.imap.ImapStore
import com.fsck.k9.mail.store.imap.OpenMode
import java.util.Collections
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.common.exception.rootCauseMessage
import net.thunderbird.core.common.mail.Flag

private const val TAG = "ImapSync"

internal class ImapSync(
    private val accountId: String,
    private val backendStorage: BackendStorage,
    private val imapStore: ImapStore,
    private val logger: Logger,
    private val messageExtractor: MessageExtractor = MessageExtractor(logger),
) {
    suspend fun sync(folder: String, syncConfig: SyncConfig, listener: SyncListener) {
        synchronizeMailboxSynchronous(folder, syncConfig, listener)
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private suspend fun synchronizeMailboxSynchronous(folder: String, syncConfig: SyncConfig, listener: SyncListener) {
        logger.info(tag = TAG) { "Synchronizing folder $folder for account $accountId" }

        var remoteFolder: ImapFolder? = null
        var backendFolder: BackendFolder? = null
        var newHighestKnownUid: Long = 0
        try {
            logger.verbose(tag = TAG) { "SYNC: About to get local folder $folder" }

            backendFolder = backendStorage.getFolder(folder)

            listener.syncStarted(folder)

            logger.verbose(tag = TAG) { "SYNC: About to get remote folder $folder" }
            remoteFolder = imapStore.getFolder(folder)

            /*
             * Synchronization process:
             *
            Open the folder
            Upload any local messages that are marked as PENDING_UPLOAD (Drafts, Sent, Trash)
            Get the message count
            Get the list of the newest K9.DEFAULT_VISIBLE_LIMIT messages
            getMessages(messageCount - K9.DEFAULT_VISIBLE_LIMIT, messageCount)
            See if we have each message locally, if not fetch it's flags and envelope
            Get and update the unread count for the folder
            Update the remote flags of any messages we have locally with an internal date newer than the remote message.
            Get the current flags for any messages we have locally but did not just download
            Update local flags
            For any message we have locally but not remotely, delete the local message to keep cache clean.
            Download larger parts of any new messages.
            (Optional) Download small attachments in the background.
             */

            /*
             * Open the remote folder. This pre-loads certain metadata like message count.
             */
            logger.verbose(tag = TAG) { "SYNC: About to open remote folder $folder" }

            if (syncConfig.expungePolicy === ExpungePolicy.ON_POLL) {
                logger.debug(tag = TAG) { "SYNC: Expunging folder $accountId:$folder" }
                if (!remoteFolder.isOpen || remoteFolder.mode != OpenMode.READ_WRITE) {
                    remoteFolder.open(OpenMode.READ_WRITE)
                }
                remoteFolder.expunge()
            }

            remoteFolder.open(OpenMode.READ_ONLY)

            listener.syncAuthenticationSuccess()

            val uidValidity = remoteFolder.getUidValidity()
            val oldUidValidity = backendFolder.getFolderExtraNumber(EXTRA_UID_VALIDITY)
            if (oldUidValidity == null && uidValidity != null) {
                logger.debug(tag = TAG) { "SYNC: Saving UIDVALIDITY for $folder" }
                backendFolder.setFolderExtraNumber(EXTRA_UID_VALIDITY, uidValidity)
            } else if (oldUidValidity != null && oldUidValidity != uidValidity) {
                logger.debug(tag = TAG) { "SYNC: UIDVALIDITY for $folder changed; clearing local message cache" }
                backendFolder.clearAllMessages()
                backendFolder.setFolderExtraNumber(EXTRA_UID_VALIDITY, uidValidity!!)
                backendFolder.setFolderExtraNumber(EXTRA_HIGHEST_KNOWN_UID, 0)
            }

            /*
             * Get the message list from the local store and create an index of
             * the uids within the list.
             */

            val highestKnownUid = backendFolder.getFolderExtraNumber(EXTRA_HIGHEST_KNOWN_UID) ?: 0
            var localUidMap: Map<String, Long?>? = backendFolder.getAllMessagesAndEffectiveDates()

            /*
             * Get the remote message count.
             */
            val remoteMessageCount = remoteFolder.messageCount

            var visibleLimit = backendFolder.visibleLimit
            if (visibleLimit < 0) {
                visibleLimit = syncConfig.defaultVisibleLimit
            }

            val remoteMessages = mutableListOf<ImapMessage>()
            val remoteUidMap = mutableMapOf<String, ImapMessage>()

            logger.verbose(tag = TAG) { "SYNC: Remote message count for folder $folder is $remoteMessageCount" }

            val earliestDate = syncConfig.earliestPollDate
            val earliestTimestamp = earliestDate?.time ?: 0L

            var remoteStart = 1
            if (remoteMessageCount > 0) {
                /* Message numbers start at 1.  */
                remoteStart = if (visibleLimit > 0) {
                    max(0, remoteMessageCount - visibleLimit) + 1
                } else {
                    1
                }

                logger.verbose(tag = TAG) {
                    "SYNC: About to get messages $remoteStart through $remoteMessageCount for folder $folder"
                }

                val headerProgress = AtomicInteger(0)
                listener.syncHeadersStarted(folder)

                val remoteMessageArray = remoteFolder.getMessages(
                    start = remoteStart,
                    end = remoteMessageCount,
                    earliestDate = earliestDate,
                    listener = null,
                )

                val messageCount = remoteMessageArray.size

                for (thisMess in remoteMessageArray) {
                    headerProgress.incrementAndGet()
                    listener.syncHeadersProgress(
                        folderServerId = folder,
                        completed = headerProgress.get(),
                        total = messageCount,
                    )

                    val uid = thisMess.uid.toLong()
                    if (uid > highestKnownUid && uid > newHighestKnownUid) {
                        newHighestKnownUid = uid
                    }

                    val localMessageTimestamp = localUidMap!![thisMess.uid]
                    if (localMessageTimestamp == null || localMessageTimestamp >= earliestTimestamp) {
                        remoteMessages.add(thisMess)
                        remoteUidMap[thisMess.uid] = thisMess
                    }
                }

                logger.verbose(tag = TAG) { "SYNC: Got ${remoteUidMap.size} messages for folder $folder" }

                listener.syncHeadersFinished(
                    folderServerId = folder,
                    totalMessagesInMailbox = headerProgress.get(),
                    numNewMessages = remoteUidMap.size,
                )
            } else if (remoteMessageCount < 0) {
                throw Exception("Message count $remoteMessageCount for folder $folder")
            }

            /*
             * Remove any messages that are in the local store but no longer on the remote store or are too old
             */
            var moreMessages = backendFolder.getMoreMessages()
            if (syncConfig.syncRemoteDeletions) {
                val destroyMessageUids = mutableListOf<String>()
                for (localMessageUid in localUidMap!!.keys) {
                    if (remoteUidMap[localMessageUid] == null) {
                        destroyMessageUids.add(localMessageUid)
                    }
                }

                if (destroyMessageUids.isNotEmpty()) {
                    moreMessages = MoreMessages.UNKNOWN
                    backendFolder.destroyMessages(destroyMessageUids)
                    for (uid in destroyMessageUids) {
                        listener.syncRemovedMessage(folderServerId = folder, messageServerId = uid)
                    }
                }
            }

            @Suppress("UNUSED_VALUE") // free memory early? (better break up the method!)
            localUidMap = null

            if (moreMessages === MoreMessages.UNKNOWN) {
                updateMoreMessages(remoteFolder, backendFolder, earliestDate, remoteStart)
            }

            /*
             * Now we download the actual content of messages.
             */
            downloadMessages(
                syncConfig = syncConfig,
                remoteFolder = remoteFolder,
                backendFolder = backendFolder,
                inputMessages = remoteMessages,
                highestKnownUid = highestKnownUid,
                listener = listener,
            )

            listener.folderStatusChanged(folder)

            /* Notify listeners that we're finally done. */

            backendFolder.setLastChecked(System.currentTimeMillis())
            backendFolder.setStatus(null)

            logger.debug(tag = TAG) {
                "Done synchronizing folder $accountId:$folder @ ${Date()}"
            }

            listener.syncFinished(folder)

            logger.info(tag = TAG) { "Done synchronizing folder $accountId:$folder" }
        } catch (e: AuthenticationFailedException) {
            listener.syncFailed(folderServerId = folder, message = "Authentication failure", exception = e)
        } catch (e: Exception) {
            logger.error(tag = TAG, throwable = e) { "synchronizeMailbox" }
            // If we don't set the last checked, it can try too often during
            // failure conditions
            val rootMessage = e.rootCauseMessage.orEmpty()
            if (backendFolder != null) {
                try {
                    backendFolder.setStatus(rootMessage)
                    backendFolder.setLastChecked(System.currentTimeMillis())
                } catch (e: Exception) {
                    logger.error(tag = TAG, throwable = e) {
                        "Could not set last checked on folder $accountId:$folder"
                    }
                }
            }

            listener.syncFailed(folderServerId = folder, message = rootMessage, exception = e)

            logger.error(tag = TAG) {
                "Failed synchronizing folder $accountId:$folder @ ${Date()}"
            }
        } finally {
            if (newHighestKnownUid > 0 && backendFolder != null) {
                logger.verbose(tag = TAG) { "Saving new highest known UID: $newHighestKnownUid" }
                backendFolder.setFolderExtraNumber(EXTRA_HIGHEST_KNOWN_UID, newHighestKnownUid)
            }
            remoteFolder?.close()
        }
    }

    suspend fun downloadMessage(syncConfig: SyncConfig, folderServerId: String, messageServerId: String) {
        val backendFolder = backendStorage.getFolder(folderServerId)
        val remoteFolder = imapStore.getFolder(folderServerId)
        try {
            remoteFolder.open(OpenMode.READ_ONLY)
            val remoteMessage = remoteFolder.getMessage(messageServerId)

            downloadMessages(
                syncConfig = syncConfig,
                remoteFolder = remoteFolder,
                backendFolder = backendFolder,
                inputMessages = listOf(remoteMessage),
                highestKnownUid = null,
                listener = SimpleSyncListener(),
            )
        } finally {
            remoteFolder.close()
        }
    }

    /**
     * Fetches the messages described by inputMessages from the remote store and writes them to local storage.
     *
     * @param remoteFolder
     * The remote folder to download messages from.
     * @param backendFolder
     * The [BackendFolder] instance corresponding to the remote folder.
     * @param inputMessages
     * A list of messages objects that store the UIDs of which messages to download.
     */
    @Suppress("LongMethod")
    private suspend fun downloadMessages(
        syncConfig: SyncConfig,
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        inputMessages: List<ImapMessage>,
        highestKnownUid: Long?,
        listener: SyncListener,
    ) {
        val folder = remoteFolder.serverId

        val syncFlagMessages = mutableListOf<ImapMessage>()
        var unsyncedMessages = mutableListOf<ImapMessage>()
        val downloadedMessageCount = AtomicInteger(0)

        val messages = inputMessages.toMutableList()
        for (message in messages) {
            evaluateMessageForDownload(
                message,
                backendFolder,
                unsyncedMessages,
                syncFlagMessages,
            )
        }

        val progress = AtomicInteger(0)
        val todo = unsyncedMessages.size + syncFlagMessages.size
        listener.syncProgress(folderServerId = folder, completed = progress.get(), total = todo)

        logger.debug(tag = TAG) { "SYNC: Have ${unsyncedMessages.size} unsynced messages" }

        messages.clear()
        val largeMessages = mutableListOf<ImapMessage>()
        val smallMessages = mutableListOf<ImapMessage>()
        if (unsyncedMessages.isNotEmpty()) {
            Collections.sort(unsyncedMessages, UidReverseComparator())
            val visibleLimit = backendFolder.visibleLimit
            val listSize = unsyncedMessages.size

            if (visibleLimit in 1 until listSize) {
                unsyncedMessages = unsyncedMessages.subList(fromIndex = 0, toIndex = visibleLimit)
            }

            logger.debug(tag = TAG) {
                "SYNC: About to fetch ${unsyncedMessages.size} unsynced messages for folder $folder"
            }

            fetchUnsyncedMessages(
                syncConfig = syncConfig,
                remoteFolder = remoteFolder,
                unsyncedMessages = unsyncedMessages,
                smallMessages = smallMessages,
                largeMessages = largeMessages,
                progress = progress,
                todo = todo,
                listener = listener,
            )

            logger.debug(tag = TAG) { "SYNC: Synced unsynced messages for folder $folder" }
        }

        logger.debug(tag = TAG) {
            "SYNC: Have ${largeMessages.size} large messages and ${smallMessages.size} small messages " +
                "out of ${unsyncedMessages.size} unsynced messages"
        }

        unsyncedMessages.clear()

        /*
         * Grab the content of the small messages first. This is going to
         * be very fast and at very worst will be a single up of a few bytes and a single
         * download of 625k.
         */
        val maxDownloadSize = syncConfig.maximumAutoDownloadMessageSize
        // TODO: Only fetch small and large messages if we have some
        downloadSmallMessages(
            remoteFolder = remoteFolder,
            backendFolder = backendFolder,
            smallMessages = smallMessages,
            progress = progress,
            downloadedMessageCount = downloadedMessageCount,
            todo = todo,
            highestKnownUid = highestKnownUid,
            listener = listener,
        )
        smallMessages.clear()

        /*
         * Now do the large messages that require more round trips.
         */
        downloadLargeMessages(
            remoteFolder = remoteFolder,
            backendFolder = backendFolder,
            largeMessages = largeMessages,
            progress = progress,
            downloadedMessageCount = downloadedMessageCount,
            todo = todo,
            highestKnownUid = highestKnownUid,
            listener = listener,
            maxDownloadSize = maxDownloadSize,
        )
        largeMessages.clear()

        /*
         * Refresh the flags for any messages in the local store that we didn't just
         * download.
         */
        refreshLocalMessageFlags(
            syncConfig = syncConfig,
            remoteFolder = remoteFolder,
            backendFolder = backendFolder,
            syncFlagMessages = syncFlagMessages,
            progress = progress,
            todo = todo,
            listener = listener,
        )

        logger.debug(tag = TAG) {
            "SYNC: Synced remote messages for folder $folder, ${downloadedMessageCount.get()} new messages"
        }
    }

    private fun evaluateMessageForDownload(
        message: ImapMessage,
        backendFolder: BackendFolder,
        unsyncedMessages: MutableList<ImapMessage>,
        syncFlagMessages: MutableList<ImapMessage>,
    ) {
        val messageServerId = message.uid
        if (message.isSet(Flag.DELETED)) {
            logger.verbose(tag = TAG) { "Message with uid $messageServerId is marked as deleted" }
            syncFlagMessages.add(message)
            return
        }

        val messagePresentLocally = backendFolder.isMessagePresent(messageServerId)
        if (!messagePresentLocally) {
            logger.verbose(tag = TAG) { "Message with uid $messageServerId has not yet been downloaded" }
            unsyncedMessages.add(message)
            return
        }

        val messageFlags = backendFolder.getMessageFlags(messageServerId)
        if (!messageFlags.contains(Flag.DELETED)) {
            logger.verbose(tag = TAG) { "Message with uid $messageServerId is present in the local store" }
            if (!messageFlags.contains(Flag.X_DOWNLOADED_FULL) && !messageFlags.contains(Flag.X_DOWNLOADED_PARTIAL)) {
                logger.verbose(tag = TAG) {
                    "Message with uid $messageServerId is not downloaded, even partially; trying again"
                }
                unsyncedMessages.add(message)
            } else {
                syncFlagMessages.add(message)
            }
        } else {
            logger.verbose(tag = TAG) { "Local copy of message with uid $messageServerId is marked as deleted" }
        }
    }

    private fun isOldMessage(messageServerId: String, highestKnownUid: Long?): Boolean {
        if (highestKnownUid == null) return false

        try {
            val messageUid = messageServerId.toLong()
            return messageUid <= highestKnownUid
        } catch (e: NumberFormatException) {
            logger.warn(tag = TAG, throwable = e) { "Couldn't parse UID: $messageServerId" }
        }

        return false
    }

    private suspend fun fetchUnsyncedMessages(
        syncConfig: SyncConfig,
        remoteFolder: ImapFolder,
        unsyncedMessages: List<ImapMessage>,
        smallMessages: MutableList<ImapMessage>,
        largeMessages: MutableList<ImapMessage>,
        progress: AtomicInteger,
        todo: Int,
        listener: SyncListener,
    ) {
        val folder = remoteFolder.serverId
        val fetchProfile = FetchProfile().apply {
            add(FetchProfile.Item.FLAGS)
            add(FetchProfile.Item.ENVELOPE)
        }

        remoteFolder.fetch(
            messages = unsyncedMessages,
            fetchProfile = fetchProfile,
            listener = object : FetchListener {
                override suspend fun onFetchResponse(message: ImapMessage, isFirstResponse: Boolean) {
                    try {
                        if (message.isSet(Flag.DELETED)) {
                            logger.verbose(tag = TAG) {
                                "Newly downloaded message $accountId:$folder:${message.uid} " +
                                    "was marked deleted on server, skipping"
                            }

                            if (isFirstResponse) {
                                progress.incrementAndGet()
                            }

                            // TODO: This might be the source of poll count errors in the UI. Is todo always the same as ofTotal
                            listener.syncProgress(folderServerId = folder, completed = progress.get(), total = todo)

                            return
                        }

                        if (syncConfig.maximumAutoDownloadMessageSize > 0 &&
                            message.size > syncConfig.maximumAutoDownloadMessageSize
                        ) {
                            largeMessages.add(message)
                        } else {
                            smallMessages.add(message)
                        }
                    } catch (e: Exception) {
                        logger.error(tag = TAG, throwable = e) { "Error while storing downloaded message." }
                    }
                }
            },
            maxDownloadSize = syncConfig.maximumAutoDownloadMessageSize,
        )
    }

    private suspend fun downloadSmallMessages(
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        smallMessages: List<ImapMessage>,
        progress: AtomicInteger,
        downloadedMessageCount: AtomicInteger,
        todo: Int,
        highestKnownUid: Long?,
        listener: SyncListener,
    ) {
        val folder = remoteFolder.serverId
        val fetchProfile = FetchProfile().apply {
            add(FetchProfile.Item.BODY)
        }

        logger.debug(tag = TAG) { "SYNC: Fetching ${smallMessages.size} small messages for folder $folder" }

        remoteFolder.fetch(
            messages = smallMessages,
            fetchProfile = fetchProfile,
            listener = object : FetchListener {
                override suspend fun onFetchResponse(message: ImapMessage, isFirstResponse: Boolean) {
                    try {
                        // Store the updated message locally
                        backendFolder.saveMessage(message, MessageDownloadState.FULL)

                        if (isFirstResponse) {
                            progress.incrementAndGet()
                            downloadedMessageCount.incrementAndGet()
                        }

                        val messageServerId = message.uid
                        logger.verbose(tag = TAG) {
                            "About to notify listeners that we got a new small message " +
                                "$accountId:$folder:$messageServerId"
                        }

                        // Update the listener with what we've found
                        listener.syncProgress(folderServerId = folder, completed = progress.get(), total = todo)

                        val isOldMessage = isOldMessage(messageServerId, highestKnownUid)
                        listener.syncNewMessage(
                            folderServerId = folder,
                            messageServerId = messageServerId,
                            isOldMessage = isOldMessage,
                        )
                    } catch (e: Exception) {
                        logger.error(tag = TAG, throwable = e) { "SYNC: fetch small messages" }
                    }
                }
            },
            maxDownloadSize = -1,
        )

        logger.debug(tag = TAG) { "SYNC: Done fetching small messages for folder $folder" }
    }

    private suspend fun downloadLargeMessages(
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        largeMessages: List<ImapMessage>,
        progress: AtomicInteger,
        downloadedMessageCount: AtomicInteger,
        todo: Int,
        highestKnownUid: Long?,
        listener: SyncListener,
        maxDownloadSize: Int,
    ) {
        val folder = remoteFolder.serverId
        val fetchProfile = FetchProfile().apply {
            add(FetchProfile.Item.STRUCTURE)
        }

        logger.debug(tag = TAG) { "SYNC: Fetching large messages for folder $folder" }

        remoteFolder.fetch(
            messages = largeMessages,
            fetchProfile = fetchProfile,
            listener = null,
            maxDownloadSize = maxDownloadSize,
        )
        for (message in largeMessages) {
            if (message.body == null) {
                downloadSaneBody(remoteFolder, backendFolder, message, maxDownloadSize)
            } else {
                downloadPartial(remoteFolder, backendFolder, message, maxDownloadSize)
            }

            val messageServerId = message.uid
            logger.verbose(tag = TAG) {
                "About to notify listeners that we got a new large message $accountId:$folder:$messageServerId"
            }

            // Update the listener with what we've found
            progress.incrementAndGet()
            downloadedMessageCount.incrementAndGet()

            listener.syncProgress(folderServerId = folder, completed = progress.get(), total = todo)

            val isOldMessage = isOldMessage(messageServerId, highestKnownUid)
            listener.syncNewMessage(
                folderServerId = folder,
                messageServerId = messageServerId,
                isOldMessage = isOldMessage,
            )
        }

        logger.debug(tag = TAG) { "SYNC: Done fetching large messages for folder $folder" }
    }

    private suspend fun refreshLocalMessageFlags(
        syncConfig: SyncConfig,
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        syncFlagMessages: List<ImapMessage>,
        progress: AtomicInteger,
        todo: Int,
        listener: SyncListener,
    ) {
        val folder = remoteFolder.serverId
        logger.debug(tag = TAG) {
            "SYNC: About to sync flags for ${syncFlagMessages.size} remote messages for folder $folder"
        }

        val fetchProfile = FetchProfile()
        fetchProfile.add(FetchProfile.Item.FLAGS)

        val undeletedMessages = mutableListOf<ImapMessage>()
        for (message in syncFlagMessages) {
            if (!message.isSet(Flag.DELETED)) {
                undeletedMessages.add(message)
            }
        }

        val maxDownloadSize = syncConfig.maximumAutoDownloadMessageSize
        remoteFolder.fetch(
            messages = undeletedMessages,
            fetchProfile = fetchProfile,
            listener = null,
            maxDownloadSize = maxDownloadSize,
        )
        for (remoteMessage in syncFlagMessages) {
            val messageChanged = syncFlags(syncConfig, backendFolder, remoteMessage)
            if (messageChanged) {
                listener.syncFlagChanged(folderServerId = folder, messageServerId = remoteMessage.uid)
            }
            progress.incrementAndGet()
            listener.syncProgress(folderServerId = folder, completed = progress.get(), total = todo)
        }
    }

    private suspend fun downloadSaneBody(
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        message: ImapMessage,
        maxDownloadSize: Int,
    ) {
        /*
         * The provider was unable to get the structure of the message, so
         * we'll download a reasonable portion of the message and mark it as
         * incomplete so the entire thing can be downloaded later if the user
         * wishes to download it.
         */
        val fetchProfile = FetchProfile()
        fetchProfile.add(FetchProfile.Item.BODY_SANE)
        /*
         *  TODO a good optimization here would be to make sure that all Stores set
         *  the proper size after this fetch and compare the before and after size. If
         *  they equal we can mark this SYNCHRONIZED instead of PARTIALLY_SYNCHRONIZED
         */
        remoteFolder.fetch(
            messages = listOf(message),
            fetchProfile = fetchProfile,
            listener = null,
            maxDownloadSize = maxDownloadSize
        )

        // Store the updated message locally
        backendFolder.saveMessage(message, MessageDownloadState.PARTIAL)
    }

    private suspend fun downloadPartial(
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        message: ImapMessage,
        maxDownloadSize: Int,
    ) {
        /*
         * We have a structure to deal with, from which
         * we can pull down the parts we want to actually store.
         * Build a list of parts we are interested in. Text parts will be downloaded
         * right now, attachments will be left for later.
         */
        val viewables = messageExtractor.collectTextParts(message)

        /*
         * Now download the parts we're interested in storing.
         */
        val bodyFactory: BodyFactory = DefaultBodyFactory(logger)
        for (part in viewables) {
            remoteFolder.fetchPart(message, part, bodyFactory, maxDownloadSize)
        }

        // Store the updated message locally
        backendFolder.saveMessage(message, MessageDownloadState.PARTIAL)
    }

    private fun syncFlags(syncConfig: SyncConfig, backendFolder: BackendFolder, remoteMessage: ImapMessage): Boolean {
        val messageServerId = remoteMessage.uid
        if (!backendFolder.isMessagePresent(messageServerId)) return false

        val localMessageFlags = backendFolder.getMessageFlags(messageServerId)
        if (localMessageFlags.contains(Flag.DELETED)) return false

        var messageChanged = false
        if (remoteMessage.isSet(Flag.DELETED)) {
            if (syncConfig.syncRemoteDeletions) {
                backendFolder.setMessageFlag(messageServerId, Flag.DELETED, true)
                messageChanged = true
            }
        } else {
            for (flag in syncConfig.syncFlags) {
                if (remoteMessage.isSet(flag) != localMessageFlags.contains(flag)) {
                    backendFolder.setMessageFlag(messageServerId, flag, remoteMessage.isSet(flag))
                    messageChanged = true
                }
            }
        }

        return messageChanged
    }

    private fun updateMoreMessages(
        remoteFolder: ImapFolder,
        backendFolder: BackendFolder,
        earliestDate: Date?,
        remoteStart: Int,
    ) {
        if (remoteStart == 1) {
            backendFolder.setMoreMessages(MoreMessages.FALSE)
        } else {
            val moreMessagesAvailable = remoteFolder.areMoreMessagesAvailable(remoteStart, earliestDate)
            val newMoreMessages = if (moreMessagesAvailable) MoreMessages.TRUE else MoreMessages.FALSE
            backendFolder.setMoreMessages(newMoreMessages)
        }
    }

    companion object {
        private const val EXTRA_UID_VALIDITY = "imapUidValidity"
        private const val EXTRA_HIGHEST_KNOWN_UID = "imapHighestKnownUid"
    }
}
