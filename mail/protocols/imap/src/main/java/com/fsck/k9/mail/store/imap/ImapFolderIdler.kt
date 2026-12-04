package com.fsck.k9.mail.store.imap

import com.fsck.k9.mail.power.WakeLock
import net.thunderbird.components.core.logging.Logger

interface ImapFolderIdler {
    fun idle(): IdleResult
    fun refresh()
    fun stop()

    companion object {
        private val connectionProvider = object : ImapConnectionProvider {
            override fun getConnection(folder: ImapFolder): ImapConnection? {
                require(folder is RealImapFolder)
                return folder.connection
            }
        }

        fun create(
            idleRefreshManager: IdleRefreshManager,
            wakeLock: WakeLock,
            imapStore: ImapStore,
            folderServerId: String,
            idleRefreshTimeoutProvider: IdleRefreshTimeoutProvider,
            logger: Logger,
        ): ImapFolderIdler {
            return RealImapFolderIdler(
                idleRefreshManager,
                wakeLock,
                imapStore,
                connectionProvider,
                folderServerId,
                idleRefreshTimeoutProvider,
                logger,
            )
        }
    }
}

enum class IdleResult {
    SYNC,
    STOPPED,
    NOT_SUPPORTED,
}
