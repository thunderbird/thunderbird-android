package net.thunderbird.feature.mail.message.list.internal.domain.usecase

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlin.random.Random
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.RemoteFolder
import net.thunderbird.feature.mail.folder.api.SpecialFolderSelection
import net.thunderbird.feature.mail.message.list.domain.SetAccountFolderOutcome
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeBackendFolderUpdater
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeBackendStorageFactory
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeLegacyAccount
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeLegacyAccountManager
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeSpecialFolderUpdater
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeSpecialFolderUpdaterFactory
import org.junit.Test
import com.fsck.k9.mail.FolderType as LegacyFolderType

@OptIn(ExperimentalUuidApi::class)
@Suppress("MaxLineLength")
class SetArchiveFolderTest {
    @Test
    fun `invoke should successfully create folder and update account when given valid input`() = runTest {
        // Arrange
        val accountUuid = Uuid.random().toHexString()
        val accounts = listOf(FakeLegacyAccount(id = AccountIdFactory.of(accountUuid)))

        val fakeBackendStorageFactory = FakeBackendStorageFactory()
        val fakeAccountManager = FakeLegacyAccountManager(accounts)
        val fakeSpecialFolderUpdaterFactory = FakeSpecialFolderUpdaterFactory()
        val testSubject =
            createTestSubject(fakeAccountManager, fakeBackendStorageFactory, fakeSpecialFolderUpdaterFactory)
        val folder = createRemoteFolder()

        // Act
        val outcome = testSubject(AccountIdFactory.of(accountUuid), folder)

        // Assert
        assertThat(outcome)
            .isInstanceOf<Outcome.Success<SetAccountFolderOutcome.Success>>()
            .prop(name = "data") { it.data }
            .isEqualTo(SetAccountFolderOutcome.Success)

        assertThat(fakeBackendStorageFactory.backendFolderUpdater.changeFolderCalls)
            .containsExactly(
                FakeBackendFolderUpdater.ChangeFolderCall(
                    folderServerId = folder.serverId,
                    name = folder.name,
                    type = LegacyFolderType.ARCHIVE,
                ),
            )
        assertThat(fakeBackendStorageFactory.backendFolderUpdater.closeCalls).isEqualTo(1)
        assertThat(fakeSpecialFolderUpdaterFactory.specialFolderUpdater.setSpecialFolderCalls)
            .containsExactly(
                FakeSpecialFolderUpdater.SetSpecialFolderCall(
                    type = FolderType.ARCHIVE,
                    folderId = folder.id,
                    selection = SpecialFolderSelection.MANUAL,
                ),
            )
        assertThat(fakeSpecialFolderUpdaterFactory.specialFolderUpdater.updateSpecialFoldersCalls).isEqualTo(1)
        // Saving the account read before the change would undo the archive folder set by the special folder updater
        assertThat(fakeAccountManager.savedAccounts).isEmpty()
    }

    @Test
    fun `invoke should return AccountNotFound when account is not found`() = runTest {
        // Arrange
        val accounts = listOf<LegacyAccount>()
        val testSubject = createTestSubject(accounts)
        val accountUuid = Uuid.random().toHexString()
        val folder = createRemoteFolder()

        // Act
        val outcome = testSubject(AccountIdFactory.of(accountUuid), folder)

        // Assert
        assertThat(outcome)
            .isInstanceOf<Outcome.Failure<SetAccountFolderOutcome.Error>>()
            .prop(name = "error") { it.error }
            .isEqualTo(SetAccountFolderOutcome.Error.AccountNotFound)
    }

    @Test
    fun `invoke should return UnhandledError when changeFolder throws MessagingException`() = runTest {
        // Arrange
        val accountUuid = Uuid.random().toHexString()
        val accounts = listOf(FakeLegacyAccount(id = AccountIdFactory.of(accountUuid)))

        val exception = MessagingException("this is an error")
        val fakeBackendStorageFactory = FakeBackendStorageFactory(
            backendFolderUpdater = FakeBackendFolderUpdater(exception = exception),
        )
        val fakeAccountManager = FakeLegacyAccountManager(accounts)
        val fakeSpecialFolderUpdaterFactory = FakeSpecialFolderUpdaterFactory()
        val testSubject =
            createTestSubject(fakeAccountManager, fakeBackendStorageFactory, fakeSpecialFolderUpdaterFactory)
        val folder = createRemoteFolder()

        // Act
        val outcome = testSubject(AccountIdFactory.of(accountUuid), folder)

        // Assert
        assertThat(outcome)
            .isInstanceOf<Outcome.Failure<SetAccountFolderOutcome.Error>>()
            .prop(name = "error") { it.error }
            .isInstanceOf<SetAccountFolderOutcome.Error.UnhandledError>()
            .prop("throwable") { it.throwable }
            .hasMessage(exception.message)

        assertThat(fakeBackendStorageFactory.backendFolderUpdater.changeFolderCalls)
            .containsExactly(
                FakeBackendFolderUpdater.ChangeFolderCall(
                    folderServerId = folder.serverId,
                    name = folder.name,
                    type = LegacyFolderType.ARCHIVE,
                ),
            )

        assertThat(fakeBackendStorageFactory.backendFolderUpdater.closeCalls).isEqualTo(1)

        assertThat(fakeSpecialFolderUpdaterFactory.specialFolderUpdater.setSpecialFolderCalls).isEmpty()
        assertThat(fakeSpecialFolderUpdaterFactory.specialFolderUpdater.updateSpecialFoldersCalls).isEqualTo(0)
        assertThat(fakeAccountManager.savedAccounts).isEmpty()
    }

    private fun createTestSubject(
        accounts: List<LegacyAccount>,
        backendStorageFactory: FakeBackendStorageFactory = FakeBackendStorageFactory(),
        specialFolderUpdaterFactory: FakeSpecialFolderUpdaterFactory = FakeSpecialFolderUpdaterFactory(),
    ): SetArchiveFolder = createTestSubject(
        accountManager = FakeLegacyAccountManager(accounts),
        backendStorageFactory = backendStorageFactory,
        specialFolderUpdaterFactory = specialFolderUpdaterFactory,
    )

    private fun createTestSubject(
        accountManager: FakeLegacyAccountManager,
        backendStorageFactory: FakeBackendStorageFactory = FakeBackendStorageFactory(),
        specialFolderUpdaterFactory: FakeSpecialFolderUpdaterFactory = FakeSpecialFolderUpdaterFactory(),
    ): SetArchiveFolder {
        return SetArchiveFolder(
            accountManager = accountManager,
            backendStorageFactory = backendStorageFactory,
            specialFolderUpdaterFactory = specialFolderUpdaterFactory,
        )
    }

    private fun createRemoteFolder(
        id: Long = Random.nextLong(from = 1, until = Long.MAX_VALUE),
        serverId: String = "remote_folder_$id",
        name: String = serverId,
    ): RemoteFolder = RemoteFolder(
        id = LegacyFolderIdFactory.of(id),
        serverId = serverId,
        name = name,
        type = FolderType.ARCHIVE,
    )
}
