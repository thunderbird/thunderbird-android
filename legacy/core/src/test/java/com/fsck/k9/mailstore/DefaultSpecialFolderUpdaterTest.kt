package com.fsck.k9.mailstore

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.ServerSettings
import kotlin.uuid.ExperimentalUuidApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.thunderbird.core.android.account.Identity
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager as SharedFakeLegacyAccountManager
import net.thunderbird.core.common.mail.Protocols
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.api.FolderDetails
import net.thunderbird.feature.mail.folder.api.RemoteFolder
import net.thunderbird.feature.mail.folder.api.SpecialFolderSelection
import net.thunderbird.feature.mail.folder.api.data.FolderError
import net.thunderbird.feature.mail.folder.api.data.repository.FolderDetailsRepository
import net.thunderbird.feature.mail.folder.api.data.repository.PartialUpdatableFolderDetails
import net.thunderbird.feature.mail.folder.api.data.repository.RemoteFolderQueryRepository
import org.junit.Test

@OptIn(ExperimentalUuidApi::class, ExperimentalCoroutinesApi::class)
class DefaultSpecialFolderUpdaterTest {
    private val accountId = AccountIdFactory.create()
    private val account = createAccount(accountId)
    private val accountManager = FakeLegacyAccountManager(initialAccounts = listOf(account))
    private val remoteFolderQueryRepository = FakeRemoteFolderQueryRepository()
    private val folderDetailsRepository = FakeFolderDetailsRepository()
    private val specialFolderSelectionStrategy = SpecialFolderSelectionStrategy()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val coroutineScope = CoroutineScope(testDispatcher)

    private val subject = DefaultSpecialFolderUpdater(
        accountManager = accountManager,
        remoteFolderQueryRepository = remoteFolderQueryRepository,
        folderDetailsRepository = folderDetailsRepository,
        specialFolderSelectionStrategy = specialFolderSelectionStrategy,
        accountId = accountId,
        coroutineScope = coroutineScope,
        logger = TestLogger(),
        ioDispatcher = testDispatcher,
    )

    @Test
    fun `updateSpecialFoldersSync should update all folders synchronously`() = runTest {
        // Arrange
        val inboxFolder = createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX")
        val draftsFolder = createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts")
        val sentFolder = createRemoteFolder(id = SENT_FOLDER_ID, type = FolderType.SENT, serverId = "Sent")
        val trashFolder = createRemoteFolder(id = TRASH_FOLDER_ID, type = FolderType.TRASH, serverId = "Trash")
        val archiveFolder = createRemoteFolder(id = ARCHIVE_FOLDER_ID, type = FolderType.ARCHIVE, serverId = "Archive")
        val spamFolder = createRemoteFolder(id = SPAM_FOLDER_ID, type = FolderType.SPAM, serverId = "Spam")

        remoteFolderQueryRepository.remoteFolders =
            listOf(inboxFolder, draftsFolder, sentFolder, trashFolder, archiveFolder, spamFolder)

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.inboxFolderId).isEqualTo(INBOX_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderId).isEqualTo(DRAFTS_FOLDER_ID)
        assertThat(updatedAccount.sentFolderId).isEqualTo(SENT_FOLDER_ID)
        assertThat(updatedAccount.trashFolderId).isEqualTo(TRASH_FOLDER_ID)
        assertThat(updatedAccount.archiveFolderId).isEqualTo(ARCHIVE_FOLDER_ID)
        assertThat(updatedAccount.spamFolderId).isEqualTo(SPAM_FOLDER_ID)
    }

    @Test
    fun `updateSpecialFolders should update all folders asynchronously`() = runTest {
        // Arrange
        val inboxFolder = createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX")
        val draftsFolder = createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts")
        remoteFolderQueryRepository.remoteFolders = listOf(inboxFolder, draftsFolder)

        // Act
        subject.updateSpecialFolders()
        testDispatcher.scheduler.advanceUntilIdle()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.inboxFolderId).isEqualTo(INBOX_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderId).isEqualTo(DRAFTS_FOLDER_ID)
    }

    @Test
    fun `updateSpecialFoldersSync should update imported folders by server ID`() = runTest {
        // Arrange
        val accountWithImports = account.copy(
            importedDraftsFolder = "ImportedDrafts",
            draftsFolderSelection = SpecialFolderSelection.MANUAL,
        )
        accountManager.updateSync(accountId) { accountWithImports }

        val draftsFolder = createRemoteFolder(
            id = IMPORTED_DRAFTS_FOLDER_ID,
            type = FolderType.REGULAR,
            serverId = "ImportedDrafts",
        )
        remoteFolderQueryRepository.remoteFolders = listOf(draftsFolder)

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.draftsFolderId).isEqualTo(IMPORTED_DRAFTS_FOLDER_ID)
        assertThat(updatedAccount.importedDraftsFolder).isNull()
    }

    @Test
    fun `updateSpecialFoldersSync should fallback to automatic selection if manual folder missing`() = runTest {
        // Arrange
        val accountWithManual = account.copy(
            draftsFolderId = MISSING_DRAFTS_FOLDER_ID,
            draftsFolderSelection = SpecialFolderSelection.MANUAL,
        )
        accountManager.updateSync(accountId) { accountWithManual }

        // Remote folders do NOT include ID 99, but has a folder named "Drafts"
        val draftsFolder = createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts")
        remoteFolderQueryRepository.remoteFolders = listOf(draftsFolder)

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.draftsFolderId).isEqualTo(DRAFTS_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderSelection).isEqualTo(SpecialFolderSelection.AUTOMATIC)
    }

    @Test
    fun `updateSpecialFoldersSync for POP3 should only update Inbox`() = runTest {
        // Arrange
        val pop3Account = account.copy(
            incomingServerSettings = account.incomingServerSettings.copy(type = Protocols.POP3),
        )
        accountManager.updateSync(accountId) { pop3Account }

        val inboxFolder = createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX")
        val draftsFolder = createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts")
        remoteFolderQueryRepository.remoteFolders = listOf(inboxFolder, draftsFolder)

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.inboxFolderId).isEqualTo(INBOX_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderId).isNull()
    }

    @Test
    fun `updateSpecialFoldersSync should keep account changes made while folders are queried`() = runTest {
        // Arrange
        remoteFolderQueryRepository.remoteFolders = listOf(
            createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX"),
            createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts"),
        )
        remoteFolderQueryRepository.onGetAll = {
            // Simulates another component saving the account, e.g. a refreshed OAuth state
            accountManager.updateSync(accountId) { it.copy(oAuthState = "refreshed") }
        }

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.oAuthState).isEqualTo("refreshed")
        assertThat(updatedAccount.inboxFolderId).isEqualTo(INBOX_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderId).isEqualTo(DRAFTS_FOLDER_ID)
    }

    @Test
    fun `setSpecialFolder should keep another special folder chosen in the meantime`() = runTest {
        // Arrange
        remoteFolderQueryRepository.remoteFolders = emptyList()
        accountManager.onFindById = {
            // Simulates another special folder being chosen after this update read the account
            accountManager.onFindById = {}
            accountManager.updateSync(accountId) {
                it.copy(
                    draftsFolderId = CHOSEN_DRAFTS_FOLDER_ID,
                    draftsFolderSelection = SpecialFolderSelection.MANUAL,
                )
            }
        }

        // Act
        subject.setSpecialFolder(FolderType.ARCHIVE, CHOSEN_ARCHIVE_FOLDER_ID, SpecialFolderSelection.MANUAL)

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.archiveFolderId).isEqualTo(CHOSEN_ARCHIVE_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderId).isEqualTo(CHOSEN_DRAFTS_FOLDER_ID)
        assertThat(updatedAccount.draftsFolderSelection).isEqualTo(SpecialFolderSelection.MANUAL)
    }

    @Test
    fun `updateSpecialFoldersSync should keep a special folder chosen while folders are queried`() = runTest {
        // Arrange
        remoteFolderQueryRepository.remoteFolders = listOf(
            createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX"),
            createRemoteFolder(id = DRAFTS_FOLDER_ID, type = FolderType.DRAFTS, serverId = "Drafts"),
            createRemoteFolder(id = ARCHIVE_FOLDER_ID, type = FolderType.REGULAR, serverId = "MyArchive"),
        )
        remoteFolderQueryRepository.onGetAll = {
            // Simulates the user choosing an archive folder while the special folders are being updated
            accountManager.updateSync(accountId) {
                it.copy(
                    archiveFolderId = ARCHIVE_FOLDER_ID,
                    archiveFolderSelection = SpecialFolderSelection.MANUAL,
                )
            }
        }

        // Act
        subject.updateSpecialFoldersSync()

        // Assert
        val updatedAccount = accountManager.findById(accountId)!!
        assertThat(updatedAccount.archiveFolderId).isEqualTo(ARCHIVE_FOLDER_ID)
        assertThat(updatedAccount.archiveFolderSelection).isEqualTo(SpecialFolderSelection.MANUAL)
        assertThat(updatedAccount.draftsFolderId).isEqualTo(DRAFTS_FOLDER_ID)
    }

    @Test
    fun `updateSpecialFoldersSync should show and sync a new inbox without touching the unified inbox setting`() =
        runTest {
            // Arrange
            accountManager.updateSync(accountId) { it.copy(inboxFolderId = OLD_INBOX_FOLDER_ID) }
            remoteFolderQueryRepository.remoteFolders = listOf(
                createRemoteFolder(id = OLD_INBOX_FOLDER_ID, type = FolderType.REGULAR, serverId = "OldInbox"),
                createRemoteFolder(id = INBOX_FOLDER_ID, type = FolderType.INBOX, serverId = "INBOX"),
            )

            // Act
            subject.updateSpecialFoldersSync()

            // Assert
            assertThat(folderDetailsRepository.partialUpdates).containsExactly(
                PartialUpdatableFolderDetails(
                    folderId = INBOX_FOLDER_ID,
                    visible = true,
                    syncEnabled = true,
                    notificationsEnabled = true,
                ),
            )
        }

    private fun createAccount(id: AccountId): LegacyAccount {
        val profile = ProfileDto(
            id = id,
            name = "name",
            color = 0,
            avatar = AvatarDto(
                accountId = id,
                avatarType = AvatarTypeDto.MONOGRAM,
                avatarMonogram = "A",
                avatarImageUri = null,
                avatarIconName = null,
            ),
        )
        val incoming = ServerSettings(
            type = Protocols.IMAP,
            host = "example.com",
            port = 993,
            connectionSecurity = ConnectionSecurity.SSL_TLS_REQUIRED,
            authenticationType = AuthType.PLAIN,
            username = "user",
            password = "pass",
            clientCertificateAlias = null,
        )
        val outgoing = ServerSettings(
            type = "smtp",
            host = "example.com",
            port = 587,
            connectionSecurity = ConnectionSecurity.STARTTLS_REQUIRED,
            authenticationType = AuthType.PLAIN,
            username = "user",
            password = "pass",
            clientCertificateAlias = null,
        )
        return LegacyAccount(
            id = id,
            name = "acc",
            email = "user@example.com",
            profile = profile,
            incomingServerSettings = incoming,
            outgoingServerSettings = outgoing,
            identities = listOf(Identity(name = "n", email = "user@example.com")),
        )
    }

    private fun createRemoteFolder(id: FolderId, type: FolderType, serverId: String): RemoteFolder {
        return RemoteFolder(id, serverId, "Folder $serverId", type)
    }

    private class FakeRemoteFolderQueryRepository : RemoteFolderQueryRepository {
        var remoteFolders: List<RemoteFolder> = emptyList()
        var onGetAll: () -> Unit = {}

        override suspend fun getAllByAccountId(accountId: AccountId): Outcome<List<RemoteFolder>, FolderError> {
            onGetAll()
            return Outcome.success(remoteFolders)
        }
    }

    private class FakeFolderDetailsRepository : FolderDetailsRepository {
        val partialUpdates = mutableListOf<PartialUpdatableFolderDetails>()

        override suspend fun findById(accountId: AccountId, folderId: FolderId): Outcome<FolderDetails?, FolderError> =
            Outcome.success(null)

        override suspend fun update(accountId: AccountId, folderDetails: FolderDetails): Outcome<Unit, FolderError> =
            Outcome.success(Unit)

        override suspend fun update(
            accountId: AccountId,
            partialUpdate: PartialUpdatableFolderDetails,
        ): Outcome<Unit, FolderError> {
            partialUpdates += partialUpdate
            return Outcome.success(Unit)
        }
    }

    private class FakeLegacyAccountManager(
        initialAccounts: List<LegacyAccount>,
    ) : SharedFakeLegacyAccountManager(initialAccounts) {
        var onFindById: () -> Unit = {}

        override fun findById(accountId: AccountId): LegacyAccount? = super.findById(accountId).also { onFindById() }
    }

    private companion object {
        val INBOX_FOLDER_ID = FolderIdFactory.create()
        val DRAFTS_FOLDER_ID = FolderIdFactory.create()
        val SENT_FOLDER_ID = FolderIdFactory.create()
        val TRASH_FOLDER_ID = FolderIdFactory.create()
        val ARCHIVE_FOLDER_ID = FolderIdFactory.create()
        val SPAM_FOLDER_ID = FolderIdFactory.create()
        val OLD_INBOX_FOLDER_ID = FolderIdFactory.create()
        val IMPORTED_DRAFTS_FOLDER_ID = FolderIdFactory.create()
        val MISSING_DRAFTS_FOLDER_ID = FolderIdFactory.create()
        val CHOSEN_ARCHIVE_FOLDER_ID = FolderIdFactory.create()
        val CHOSEN_DRAFTS_FOLDER_ID = FolderIdFactory.create()
    }
}
