package com.fsck.k9.mail.store.imap

import com.fsck.k9.mail.power.WakeLock
import java.io.IOException
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.common.exception.MessagingException

private const val TAG = "RealImapFolderIdler"

private const val SOCKET_EXTRA_TIMEOUT_MS = 2 * 60 * 1000L

internal class RealImapFolderIdler(
    private val idleRefreshManager: IdleRefreshManager,
    private val wakeLock: WakeLock,
    private val imapStore: ImapStore,
    private val connectionProvider: ImapConnectionProvider,
    private val folderServerId: String,
    private val idleRefreshTimeoutProvider: IdleRefreshTimeoutProvider,
    private val logger: Logger,
) : ImapFolderIdler {
    private val logTag = "ImapFolderIdler[$folderServerId]"

    private var folder: ImapFolder? = null

    @get:Synchronized
    @set:Synchronized
    private var idleRefreshTimer: IdleRefreshTimer? = null

    @Volatile
    private var stopIdle = false

    private var idleSent = false
    private var doneSent = false

    override fun idle(): IdleResult {
        logger.verbose(tag = TAG) { "$logTag.idle()" }

        val folder = imapStore.getFolder(folderServerId).also { this.folder = it }
        folder.open(OpenMode.READ_ONLY)

        try {
            return folder.idle().also { idleResult ->
                logger.verbose(tag = TAG) { "$logTag.idle(): result=$idleResult" }
            }
        } finally {
            folder.close()
        }
    }

    @Synchronized
    override fun refresh() {
        logger.verbose(tag = TAG) { "$logTag.refresh()" }
        endIdle()
    }

    @Synchronized
    override fun stop() {
        logger.verbose(tag = TAG) { "$logTag.stop()" }
        stopIdle = true
        endIdle()
    }

    private fun endIdle() {
        if (idleSent && !doneSent) {
            idleRefreshTimer?.cancel()

            try {
                sendDone()
            } catch (e: IOException) {
                logger.verbose(tag = TAG, throwable = e) { "$logTag: IOException while sending DONE" }
            }
        }
    }

    private fun ImapFolder.idle(): IdleResult {
        var result = IdleResult.STOPPED

        val connection = connectionProvider.getConnection(this)!!
        if (!connection.isIdleCapable) {
            logger.warn(tag = TAG) { "$logTag: IDLE not supported by server" }
            return IdleResult.NOT_SUPPORTED
        }

        stopIdle = false
        do {
            synchronized(this) {
                idleSent = false
                doneSent = false
            }

            connection.setSocketDefaultReadTimeout()

            val tag = connection.sendCommand("IDLE", false)

            synchronized(this) {
                idleSent = true
            }

            var receivedRelevantResponse = false
            do {
                val response = connection.readResponse()
                if (response.tag == tag) {
                    logger.warn(tag = TAG) {
                        "$logTag.idle(): IDLE command completed without a continuation request response"
                    }
                    return IdleResult.NOT_SUPPORTED
                } else if (response.isRelevant) {
                    receivedRelevantResponse = true
                }
            } while (!response.isContinuationRequested)

            if (receivedRelevantResponse) {
                logger.verbose(tag = TAG) {
                    "$logTag.idle(): Received a relevant untagged response right after sending IDLE command"
                }
                result = IdleResult.SYNC
                stopIdle = true
                sendDone()
            } else {
                connection.setSocketIdleReadTimeout()
            }

            var response: ImapResponse
            do {
                idleRefreshTimer = idleRefreshManager.startTimer(
                    timeout = idleRefreshTimeoutProvider.idleRefreshTimeoutMs,
                    callback = ::idleRefresh,
                )

                wakeLock.release()

                try {
                    response = connection.readResponse()
                } finally {
                    wakeLock.acquire()
                    idleRefreshTimer?.cancel()
                }

                if (response.isRelevant && !stopIdle) {
                    logger.verbose(tag = TAG) { "$logTag.idle(): Received a relevant untagged response during IDLE" }
                    result = IdleResult.SYNC
                    stopIdle = true
                    sendDone()
                } else if (!response.isTagged) {
                    logger.verbose(tag = TAG) { "$logTag.idle(): Ignoring untagged response" }
                }
            } while (response.tag != tag)

            if (!response.isOk) {
                throw MessagingException("Received non-OK response to IDLE command")
            }
        } while (!stopIdle)

        connection.setSocketDefaultReadTimeout()

        return result
    }

    @Synchronized
    private fun idleRefresh() {
        logger.verbose(tag = TAG) { "$logTag.idleRefresh()" }

        if (!idleSent || doneSent) {
            logger.verbose(tag = TAG) { "$logTag: Connection is not in a state where it can be refreshed." }
            return
        }

        try {
            sendDone()
        } catch (e: IOException) {
            logger.verbose(tag = TAG, throwable = e) { "$logTag: IOException while sending DONE" }
        }
    }

    @Synchronized
    private fun sendDone() {
        val folder = folder ?: return
        val connection = connectionProvider.getConnection(folder) ?: return

        synchronized(connection) {
            if (connection.isConnected) {
                doneSent = true
                connection.setSocketDefaultReadTimeout()
                try {
                    connection.sendContinuation("DONE")
                } catch (e: IOException) {
                    logger.verbose(tag = TAG, throwable = e) { "$logTag: IOException while sending DONE" }
                    throw e
                }
            }
        }
    }

    private fun ImapConnection.setSocketIdleReadTimeout() {
        setSocketReadTimeout((idleRefreshTimeoutProvider.idleRefreshTimeoutMs + SOCKET_EXTRA_TIMEOUT_MS).toInt())
    }

    private val ImapResponse.isRelevant: Boolean
        get() {
            return if (!isTagged && size >= 2) {
                ImapResponseParser.equalsIgnoreCase(get(1), "EXISTS") ||
                    ImapResponseParser.equalsIgnoreCase(get(1), "EXPUNGE") ||
                    ImapResponseParser.equalsIgnoreCase(get(1), "FETCH")
            } else {
                false
            }
        }

    private val ImapResponse.isOk: Boolean
        get() = isTagged && size >= 1 && ImapResponseParser.equalsIgnoreCase(get(0), Responses.OK)
}
