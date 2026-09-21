@file:Suppress("MaxLineLength")

package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.common.state.sideeffect.StateSideEffectHandler
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.UnifiedAccountId
import net.thunderbird.feature.account.avatar.Avatar
import net.thunderbird.feature.account.profile.AccountProfile
import net.thunderbird.feature.account.profile.AccountProfileRepository
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.RemoteFolder
import net.thunderbird.feature.mail.folder.api.data.repository.FolderQueryRepository
import net.thunderbird.feature.mail.folder.api.data.repository.RemoteFolderQueryRepository
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeFolderQueryRepository
import net.thunderbird.feature.mail.message.list.internal.fakes.FakeRemoteFolderQueryRepository
import net.thunderbird.feature.mail.message.list.internal.fakes.RecordingSuspendFunction
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factory.LoadFolderInformationSideEffectFactory
import net.thunderbird.feature.mail.message.list.ui.event.FolderEvent
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.Account
import net.thunderbird.feature.mail.message.list.ui.state.Folder
import net.thunderbird.feature.mail.message.list.ui.state.MessageListState
import net.thunderbird.feature.mail.folder.api.Folder as MailFolder

class LoadFolderInformationSideEffectTest : BaseSideEffectHandlerTest() {
    @Test
    fun `handle() should return Consumed when event is LoadConfigurations and folderId is set and accountIds size is one`() =
        runTest {
            // Arrange
            val accountId = AccountIdFactory.create()
            val folderId = LegacyFolderIdFactory.of(1L)
            val folder = createMailFolder(id = folderId, name = "Inbox", isLocalOnly = true)
            val testSubject = createTestSubject(
                accountIds = setOf(accountId),
                folderId = folderId,
                folderQueryRepository = createFolderQueryRepository(
                    accountId = accountId,
                    folderId = folderId,
                    folder = folder,
                ),
            )

            // Act
            val result = testSubject.handle(
                event = MessageListEvent.LoadConfigurations,
                oldState = MessageListState.WarmingUp(),
                newState = createReadyWarmingUpState(),
            )

            // Assert
            assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Consumed)
        }

    @Test
    fun `handle() should return Ignored when event is not LoadConfigurations`() = runTest {
        // Arrange
        val testSubject = createTestSubject(
            accountIds = setOf(AccountIdFactory.create()),
            folderId = LegacyFolderIdFactory.of(1L),
        )

        // Act
        val result = testSubject.handle(
            event = MessageListEvent.AllConfigsReady,
            oldState = MessageListState.WarmingUp(),
            newState = createReadyWarmingUpState(),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Ignored)
    }

    @Test
    fun `handle() should return Consumed when folderId is null for unified folder`() = runTest {
        // Arrange
        val testSubject = createTestSubject(
            accountIds = setOf(AccountIdFactory.create()),
            folderId = null,
        )

        // Act
        val result = testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Consumed)
    }

    @Test
    fun `handle() should dispatch unified folder when folderId is null`() = runTest {
        // Arrange
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val testSubject = createTestSubject(
            accountIds = setOf(AccountIdFactory.create()),
            folderId = null,
            dispatch = dispatch.function,
        )

        // Act
        testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(dispatch.calls).containsExactly(
            FolderEvent.FolderLoaded(
                folder = Folder(
                    id = "unified_inbox",
                    account = Account(id = UnifiedAccountId, color = Color.Unspecified),
                    name = "Unified Inbox",
                    type = FolderType.INBOX,
                ),
            ),
        )
    }

    @Test
    fun `handle() should use first accountId when multiple accountIds provided`() = runTest {
        // Arrange
        val firstAccountId = AccountIdFactory.create()
        val secondAccountId = AccountIdFactory.create()
        val folderId = LegacyFolderIdFactory.of(1L)
        val folder = createMailFolder(id = folderId, name = "Inbox", isLocalOnly = true)
        val expectedColor = Color.DarkGray
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val testSubject = createTestSubject(
            accountIds = setOf(firstAccountId, secondAccountId),
            folderId = folderId,
            dispatch = dispatch.function,
            folderQueryRepository = createFolderQueryRepository(
                accountId = firstAccountId,
                folderId = folderId,
                folder = folder,
            ),
            profileRepository = FakeAccountProfileRepository(
                profiles = listOf(
                    createAccountProfile(accountId = firstAccountId, color = expectedColor),
                    createAccountProfile(accountId = secondAccountId),
                ),
            ),
        )

        // Act
        val result = testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(result).isEqualTo(StateSideEffectHandler.ConsumeResult.Consumed)
        assertThat(dispatch.calls).containsExactly(
            FolderEvent.FolderLoaded(
                folder = Folder(
                    id = "local_folder",
                    account = Account(id = firstAccountId, color = expectedColor),
                    name = "Inbox",
                    type = FolderType.INBOX,
                ),
            ),
        )
    }

    @Test
    fun `handle() should dispatch FolderLoaded for local only folder`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val folderId = LegacyFolderIdFactory.of(7L)
        val folder = createMailFolder(id = folderId, name = "Local", isLocalOnly = true)
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val folderQueryRepository = createFolderQueryRepository(
            accountId = accountId,
            folderId = folderId,
            folder = folder,
        )
        val expectedColor = Color.Magenta
        val testSubject = createTestSubject(
            accountIds = setOf(accountId),
            folderId = folderId,
            dispatch = dispatch.function,
            folderQueryRepository = folderQueryRepository,
            profileRepository = FakeAccountProfileRepository(
                profiles = listOf(createAccountProfile(accountId = accountId, expectedColor)),
            ),
        )

        // Act
        testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(dispatch.calls).containsExactly(
            FolderEvent.FolderLoaded(
                folder = Folder(
                    id = "local_folder",
                    account = Account(id = accountId, color = expectedColor),
                    name = "Local",
                    type = FolderType.INBOX,
                ),
            ),
        )
    }

    @Test
    fun `handle() should dispatch FolderLoaded for remote folder`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val folderId = LegacyFolderIdFactory.of(9L)
        val folder = createMailFolder(id = folderId, name = "Remote", isLocalOnly = false)
        val remoteFolder = RemoteFolder(
            id = folderId,
            serverId = "server-id",
            name = "Remote",
            type = FolderType.INBOX,
        )
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val folderQueryRepository = createFolderQueryRepository(
            accountId = accountId,
            folderId = folderId,
            folder = folder,
        )
        val remoteFolderQueryRepository = createRemoteFolderQueryRepository(
            accountId = accountId,
            remoteFolders = listOf(remoteFolder),
        )
        val expectedColor = Color.Blue
        val testSubject = createTestSubject(
            accountIds = setOf(accountId),
            folderId = folderId,
            dispatch = dispatch.function,
            folderQueryRepository = folderQueryRepository,
            remoteFolderQueryRepository = remoteFolderQueryRepository,
            profileRepository = FakeAccountProfileRepository(
                profiles = listOf(createAccountProfile(accountId = accountId, expectedColor)),
            ),
        )

        // Act
        testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(dispatch.calls).containsExactly(
            FolderEvent.FolderLoaded(
                folder = Folder(
                    id = "server-id",
                    account = Account(id = accountId, color = expectedColor),
                    name = "Remote",
                    type = FolderType.INBOX,
                ),
            ),
        )
    }

    @Test
    fun `handle() should dispatch FolderLoaded with account color from profile`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val folderId = LegacyFolderIdFactory.of(5L)
        val folder = createMailFolder(id = folderId, name = "Inbox", isLocalOnly = true)
        val expectedColor = 0xFF0000FF.toInt()
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val testSubject = createTestSubject(
            accountIds = setOf(accountId),
            folderId = folderId,
            dispatch = dispatch.function,
            folderQueryRepository = createFolderQueryRepository(
                accountId = accountId,
                folderId = folderId,
                folder = folder,
            ),
            profileRepository = FakeAccountProfileRepository(
                profiles = listOf(
                    AccountProfile(
                        id = accountId,
                        name = "Test",
                        color = expectedColor,
                        avatar = Avatar.Monogram(
                            accountId = accountId,
                            value = "T",
                        ),
                    ),
                ),
            ),
        )

        // Act
        testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(dispatch.calls).containsExactly(
            FolderEvent.FolderLoaded(
                folder = Folder(
                    id = "local_folder",
                    account = Account(id = accountId, color = Color(expectedColor)),
                    name = "Inbox",
                    type = FolderType.INBOX,
                ),
            ),
        )
    }

    @Test
    fun `handle() should not dispatch when folder is null`() = runTest {
        // Arrange
        val accountId = AccountIdFactory.create()
        val folderId = LegacyFolderIdFactory.of(10L)
        val dispatch = RecordingSuspendFunction<MessageListEvent>()
        val folderQueryRepository = createFolderQueryRepository(
            accountId = accountId,
            folderId = folderId,
            folder = null,
        )
        val testSubject = createTestSubject(
            accountIds = setOf(accountId),
            folderId = folderId,
            dispatch = dispatch.function,
            folderQueryRepository = folderQueryRepository,
        )

        // Act
        testSubject.handle(
            event = MessageListEvent.LoadConfigurations,
            oldState = MessageListState.WarmingUp(),
            newState = MessageListState.WarmingUp(),
        )

        // Assert
        assertThat(dispatch.calls).isEmpty()
    }

    @Test
    fun `handle() should throw NoSuchElementException when remote folder data is missing for non-local folder`() =
        runTest {
            // Arrange
            val accountId = AccountIdFactory.create()
            val folderId = LegacyFolderIdFactory.of(11L)
            val folder = createMailFolder(id = folderId, name = "Remote", isLocalOnly = false)
            val remoteFolder = RemoteFolder(
                id = LegacyFolderIdFactory.of(999L),
                serverId = "other",
                name = "Other",
                type = FolderType.INBOX,
            )
            val dispatch = RecordingSuspendFunction<MessageListEvent>()
            val folderQueryRepository = createFolderQueryRepository(
                accountId = accountId,
                folderId = folderId,
                folder = folder,
            )
            val remoteFolderQueryRepository = createRemoteFolderQueryRepository(
                accountId = accountId,
                remoteFolders = listOf(remoteFolder),
            )
            val expectedColor = Color.Cyan
            val testSubject = createTestSubject(
                accountIds = setOf(accountId),
                folderId = folderId,
                dispatch = dispatch.function,
                folderQueryRepository = folderQueryRepository,
                remoteFolderQueryRepository = remoteFolderQueryRepository,
                profileRepository = FakeAccountProfileRepository(
                    profiles = listOf(createAccountProfile(accountId = accountId, expectedColor)),
                ),
            )

            // Act & Assert
            assertFailure {
                testSubject.handle(
                    event = MessageListEvent.LoadConfigurations,
                    oldState = MessageListState.WarmingUp(),
                    newState = MessageListState.WarmingUp(),
                )
            }.isInstanceOf<NoSuchElementException>()
        }

    @Test
    fun `factory should create LoadFolderInformationSideEffect`() {
        // Arrange
        val factory = LoadFolderInformationSideEffectFactory(
            accountIds = setOf(AccountIdFactory.create()),
            folderId = 1L,
            logger = TestLogger(),
            folderQueryRepository = createFolderQueryRepository(
                accountId = AccountIdFactory.create(),
                folderId = LegacyFolderIdFactory.of(1L),
                folder = null,
            ),
            remoteFolderQueryRepository = FakeRemoteFolderQueryRepository(),
            profileRepository = FakeAccountProfileRepository(),
        )

        // Act
        val result = factory.create(
            scope = TestScope(),
            dispatch = {},
            dispatchUiEffect = {},
        )

        // Assert
        assertThat(result).isInstanceOf(LoadFolderInformationSideEffect::class)
    }

    private fun createTestSubject(
        accountIds: Set<AccountId> = setOf(AccountIdFactory.create()),
        folderId: FolderId? = LegacyFolderIdFactory.of(1L),
        dispatch: suspend (MessageListEvent) -> Unit = {},
        logger: Logger = TestLogger(),
        folderQueryRepository: FolderQueryRepository = FakeFolderQueryRepository(),
        remoteFolderQueryRepository: RemoteFolderQueryRepository = FakeRemoteFolderQueryRepository(),
        profileRepository: AccountProfileRepository = FakeAccountProfileRepository(
            profiles = accountIds.map(::createAccountProfile),
        ),
    ) = LoadFolderInformationSideEffect(
        accountIds = accountIds,
        folderId = folderId?.let { LegacyFolderIdFactory.toLegacyId(folderId) },
        dispatch = dispatch,
        logger = logger,
        folderQueryRepository = folderQueryRepository,
        remoteFolderQueryRepository = remoteFolderQueryRepository,
        profileRepository = profileRepository,
    )

    private fun createFolderQueryRepository(
        accountId: AccountId,
        folderId: FolderId,
        folder: MailFolder?,
    ): FolderQueryRepository = FakeFolderQueryRepository(
        localFolders = mapOf(accountId to listOfNotNull(folder?.copy(id = folderId))),
    )

    private fun createRemoteFolderQueryRepository(
        accountId: AccountId,
        remoteFolders: List<RemoteFolder>,
    ): RemoteFolderQueryRepository = FakeRemoteFolderQueryRepository(
        remoteFolders = mapOf(accountId to remoteFolders),
    )

    private fun createMailFolder(
        id: FolderId?,
        name: String,
        isLocalOnly: Boolean,
        type: FolderType = FolderType.INBOX,
    ) = MailFolder(
        id = id ?: FolderIdFactory.create(),
        name = name,
        type = type,
        isLocalOnly = isLocalOnly,
    )

    private fun createAccountProfile(accountId: AccountId, color: Color = Color.Unspecified): AccountProfile =
        AccountProfile(
            id = accountId,
            name = "Test $accountId",
            color = color.toArgb(),
            avatar = Avatar.Monogram(
                accountId = accountId,
                value = "T",
            ),
        )

    private class FakeAccountProfileRepository(
        profiles: List<AccountProfile> = emptyList(),
    ) : AccountProfileRepository {
        private val profiles = flowOf(profiles)
        override fun getAll(): Flow<List<AccountProfile>> = profiles

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun getById(id: AccountId): Flow<AccountProfile?> = profiles
            .flatMapConcat { it.asFlow() }
            .filter { it.id == id }

        override suspend fun update(accountProfile: AccountProfile) {
            error("Not implemented")
        }
    }
}
