package com.fsck.k9.backend.pop3

import app.k9mail.backend.testing.InMemoryBackendStorage
import assertk.assertThat
import assertk.assertions.containsAtLeast
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import com.fsck.k9.backend.api.BackendFolder
import com.fsck.k9.backend.api.BackendStorage
import com.fsck.k9.backend.api.FolderInfo
import com.fsck.k9.backend.api.SyncConfig
import com.fsck.k9.backend.api.SyncListener
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.FolderType
import com.fsck.k9.mail.ServerSettings
import com.fsck.k9.mail.ssl.TrustedSocketFactory
import com.fsck.k9.mail.store.pop3.Pop3Store
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Socket
import java.net.SocketAddress
import java.util.Date
import net.thunderbird.components.core.logging.testing.TestLogger
import org.junit.Test

private const val ACCOUNT_ID = "account-id"
private const val FOLDER_SERVER_ID = "INBOX"

class Pop3SyncTest {
    private val logger = TestLogger()
    private val socketFactory = FakeSocketFactory()
    private val backendStorage = InMemoryBackendStorage(logger).apply {
        createFolderUpdater().use { updater ->
            updater.createFolders(listOf(FolderInfo(FOLDER_SERVER_ID, "Inbox", FolderType.INBOX)))
        }
    }
    private val remoteStore = Pop3Store(
        ServerSettings(
            type = "pop3",
            host = "127.0.0.1",
            port = 995,
            connectionSecurity = ConnectionSecurity.SSL_TLS_REQUIRED,
            authenticationType = AuthType.PLAIN,
            username = "user",
            password = "password",
            clientCertificateAlias = null,
        ),
        socketFactory,
        logger,
    )
    private val listener = RecordingSyncListener()
    private val syncStorage = object : BackendStorage by backendStorage {
        override fun getFolder(folderServerId: String): BackendFolder =
            object : BackendFolder by backendStorage.getFolder(folderServerId) {
                // The in-memory folder doesn't implement this query; this test mailbox is empty.
                override fun getOldestMessageDate(): Date? = null
            }
    }
    private val testSubject = Pop3Sync(ACCOUNT_ID, syncStorage, remoteStore, logger)
    private val syncConfig = SyncConfig(
        expungePolicy = SyncConfig.ExpungePolicy.MANUALLY,
        earliestPollDate = null,
        syncRemoteDeletions = true,
        maximumAutoDownloadMessageSize = 1000,
        defaultVisibleLimit = 25,
        syncFlags = emptySet(),
    )

    @Test
    fun `successful sync logs account ID`() {
        // Arrange
        val expectedStart = "Synchronizing folder $ACCOUNT_ID:$FOLDER_SERVER_ID"
        val expectedEnd = "Done synchronizing folder $ACCOUNT_ID:$FOLDER_SERVER_ID"

        // Act
        testSubject.sync(FOLDER_SERVER_ID, syncConfig, listener)

        // Assert
        assertThat(logger.events.map { it.message }).containsAtLeast(expectedStart, expectedEnd)
        assertThat(listener.finishedFolders).isEqualTo(listOf(FOLDER_SERVER_ID))
        assertThat(listener.failedFolders).isEmpty()
    }

    @Test
    fun `failed sync logs account ID`() {
        // Arrange
        socketFactory.failOnConnect = true

        // Act
        testSubject.sync(FOLDER_SERVER_ID, syncConfig, listener)

        // Assert
        val messages = logger.events.map { it.message }
        assertThat(messages).containsAtLeast("Synchronizing folder $ACCOUNT_ID:$FOLDER_SERVER_ID")
        assertThat(messages.any { it.startsWith("Failed synchronizing folder $ACCOUNT_ID:$FOLDER_SERVER_ID @ ") })
            .isTrue()
        assertThat(listener.failedFolders).isEqualTo(listOf(FOLDER_SERVER_ID))
        assertThat(listener.finishedFolders).isEmpty()
    }

    private class FakeSocketFactory : TrustedSocketFactory {
        var failOnConnect = false

        override fun createSocket(socket: Socket?, host: String, port: Int, clientCertificateAlias: String?): Socket {
            if (failOnConnect) throw IOException("Connection failed")
            return FakeSocket()
        }
    }

    private class FakeSocket : Socket() {
        private val response = (
            "+OK ready\r\n" +
                "-ERR CAPA unsupported\r\n" +
                "+OK user accepted\r\n" +
                "+OK authenticated\r\n" +
                "+OK 0 0\r\n" +
                "+OK goodbye\r\n"
            ).byteInputStream()
        private val output = ByteArrayOutputStream()

        override fun connect(endpoint: SocketAddress, timeout: Int) = Unit
        override fun setSoTimeout(timeout: Int) = Unit
        override fun isConnected() = true
        override fun isClosed() = false
        override fun getInputStream() = response
        override fun getOutputStream() = output
    }

    private class RecordingSyncListener : SyncListener {
        val finishedFolders = mutableListOf<String>()
        val failedFolders = mutableListOf<String>()

        override fun syncStarted(folderServerId: String) = Unit
        override fun syncAuthenticationSuccess() = Unit
        override fun syncHeadersStarted(folderServerId: String) = Unit
        override fun syncHeadersProgress(folderServerId: String, completed: Int, total: Int) = Unit
        override fun syncHeadersFinished(
            folderServerId: String,
            totalMessagesInMailbox: Int,
            numNewMessages: Int,
        ) = Unit
        override fun syncProgress(folderServerId: String, completed: Int, total: Int) = Unit
        override fun syncNewMessage(folderServerId: String, messageServerId: String, isOldMessage: Boolean) = Unit
        override fun syncRemovedMessage(folderServerId: String, messageServerId: String) = Unit
        override fun syncFlagChanged(folderServerId: String, messageServerId: String) = Unit
        override fun folderStatusChanged(folderServerId: String) = Unit

        override fun syncFinished(folderServerId: String) {
            finishedFolders += folderServerId
        }

        override fun syncFailed(folderServerId: String, message: String, exception: Exception?) {
            failedFolders += folderServerId
        }
    }
}
