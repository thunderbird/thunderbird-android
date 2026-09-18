package app.k9mail.legacy.mailstore.folder.push

import app.cash.turbine.test
import app.k9mail.legacy.mailstore.FakeMessageStoreFactory
import app.k9mail.legacy.mailstore.FakeRemoteFolderDetailsRepository
import app.k9mail.legacy.mailstore.FolderSettingsChangedListener
import app.k9mail.legacy.mailstore.ListenableMessageStore
import app.k9mail.legacy.mailstore.MessageStoreManager
import app.k9mail.legacy.mailstore.RemoteFolderDetails
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import net.thunderbird.account.fake.FakeAccountData.ACCOUNT_ID_OTHER_RAW
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.RemoteFolder
import net.thunderbird.feature.mail.folder.api.data.FolderError
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

private val INBOX_FOLDER_ID = LegacyFolderIdFactory.of(1L)
private val ARCHIVE_FOLDER_ID = LegacyFolderIdFactory.of(2L)

@Suppress("MaxLineLength")
class DefaultPushFoldersQueryRepositoryTest {

    private val accountId = AccountIdFactory.create()
    private val messageStore = mock<ListenableMessageStore>()
    private val messageStoreFactory = FakeMessageStoreFactory(
        messageStoresById = mapOf(accountId to messageStore),
    )
    private val messageStoreManager = MessageStoreManager(messageStoreFactory)
    private val remoteFolderDetailsRepository = FakeRemoteFolderDetailsRepository()
    private val testSubject = DefaultPushFoldersQueryRepository(
        logger = TestLogger(),
        messageStoreManager = messageStoreManager,
        remoteFolderDetailsRepository = remoteFolderDetailsRepository,
        ioDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `getAllByAccountId should return Success with push enabled folders`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(
                createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = true),
                createRemoteFolderDetails(id = ARCHIVE_FOLDER_ID, name = "Archive", isPushEnabled = false),
            ),
        )

        // Act
        val result = testSubject.getAllByAccountId(accountId)

        // Assert
        assertThat(result).isEqualTo(
            Outcome.success(
                listOf(
                    RemoteFolder(
                        id = INBOX_FOLDER_ID,
                        serverId = "serverId",
                        name = "Inbox",
                        type = FolderType.REGULAR,
                    ),
                ),
            ),
        )
    }

    @Test
    fun `getAllByAccountId should return Failure with NotFound when there are no push enabled folders`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = false)),
        )

        // Act
        val result = testSubject.getAllByAccountId(accountId)

        // Assert
        assertThat(result).isEqualTo(Outcome.failure(FolderError.NotFound))
    }

    @Test
    fun `getAllByAccountId should return Failure with NotFound when there are no folders at all`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(emptyList())

        // Act
        val result = testSubject.getAllByAccountId(accountId)

        // Assert
        assertThat(result).isEqualTo(Outcome.failure(FolderError.NotFound))
    }

    @Test
    fun `getAllByAccountId should return Failure with AccountNotFound when the folder details repository returns AccountNotFound`() =
        runTest {
            // Arrange
            val error = FolderError.AccountNotFound(throwable = IllegalStateException("Account not found: $accountId"))
            remoteFolderDetailsRepository.outcome = Outcome.failure(error)

            // Act
            val result = testSubject.getAllByAccountId(accountId)

            // Assert
            assertThat(result).isEqualTo(Outcome.failure(error))
        }

    @Test
    fun `getAllByAccountId should return Failure with FailedToQueryDatabase when the folder details repository returns FailedToQueryDatabase`() =
        runTest {
            // Arrange
            val exception = MessagingException("failed to fetch folders")
            val failure =
                FolderError.FailedToQueryDatabase(message = "Failed to query database.", throwable = exception)
            remoteFolderDetailsRepository.outcome = Outcome.failure(failure)

            // Act
            val outcome = testSubject.getAllByAccountId(accountId)
            // Assert
            assertThat(outcome)
                .isInstanceOf<Outcome.Failure<FolderError>>()
                .prop(Outcome.Failure<FolderError>::error).all {
                    isEqualTo(failure)
                    isInstanceOf<FolderError.FailedToQueryDatabase>()
                        .prop(FolderError.FailedToQueryDatabase::throwable)
                        .isEqualTo(exception)
                }
        }

    @Test
    fun `observeAllByAccountId should emit the current push folders on subscription`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = true)),
        )

        // Act & Assert
        testSubject.observeAllByAccountId(accountId).test {
            assertThat(awaitItem()).isEqualTo(
                Outcome.success(
                    listOf(
                        RemoteFolder(
                            id = INBOX_FOLDER_ID,
                            serverId = "serverId",
                            name = "Inbox",
                            type = FolderType.REGULAR,
                        ),
                    ),
                ),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observeAllByAccountId should emit an updated result when folder settings change`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = false)),
        )
        val listenerCaptor = argumentCaptor<FolderSettingsChangedListener>()

        // Act & Assert
        testSubject.observeAllByAccountId(accountId).test {
            assertThat(awaitItem()).isEqualTo(Outcome.failure(FolderError.NotFound))

            verify(messageStore).addFolderSettingsChangedListener(listenerCaptor.capture())
            remoteFolderDetailsRepository.outcome = Outcome.success(
                listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = true)),
            )
            listenerCaptor.firstValue.onFolderSettingsChanged()

            assertThat(awaitItem()).isEqualTo(
                Outcome.success(
                    listOf(
                        RemoteFolder(
                            id = INBOX_FOLDER_ID,
                            serverId = "serverId",
                            name = "Inbox",
                            type = FolderType.REGULAR,
                        ),
                    ),
                ),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observeAllByAccountId should not emit duplicate consecutive results`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = true)),
        )
        val listenerCaptor = argumentCaptor<FolderSettingsChangedListener>()

        // Act & Assert
        testSubject.observeAllByAccountId(accountId).test {
            assertThat(awaitItem()).isInstanceOf(Outcome.Success::class)

            verify(messageStore).addFolderSettingsChangedListener(listenerCaptor.capture())
            listenerCaptor.firstValue.onFolderSettingsChanged()

            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observeAllByAccountId should remove the folder settings listener when the flow is cancelled`() = runTest {
        // Arrange
        remoteFolderDetailsRepository.outcome = Outcome.success(
            listOf(createRemoteFolderDetails(id = INBOX_FOLDER_ID, name = "Inbox", isPushEnabled = true)),
        )
        val listenerCaptor = argumentCaptor<FolderSettingsChangedListener>()

        // Act
        testSubject.observeAllByAccountId(accountId).test {
            awaitItem()
            verify(messageStore).addFolderSettingsChangedListener(listenerCaptor.capture())
            cancelAndIgnoreRemainingEvents()
        }

        // Assert
        verify(messageStore).removeFolderSettingsChangedListener(listenerCaptor.firstValue)
    }

    @Test
    fun `observeAllByAccountId should throw when account does not exist`() = runTest {
        // Arrange
        val unknownAccountId = AccountIdFactory.of(ACCOUNT_ID_OTHER_RAW)

        // Act & Assert
        testSubject.observeAllByAccountId(unknownAccountId).test {
            assertThat(awaitError()).isInstanceOf(IllegalStateException::class)
        }
    }

    private fun createRemoteFolderDetails(
        id: FolderId,
        name: String,
        isPushEnabled: Boolean,
    ): RemoteFolderDetails = RemoteFolderDetails(
        folder = RemoteFolder(id = id, serverId = "serverId", name = name, type = FolderType.REGULAR),
        isInTopGroup = false,
        isSyncEnabled = true,
        isVisible = true,
        isNotificationsEnabled = true,
        isPushEnabled = isPushEnabled,
    )
}

