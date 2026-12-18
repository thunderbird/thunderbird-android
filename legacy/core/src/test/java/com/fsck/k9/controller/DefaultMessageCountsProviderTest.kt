package com.fsck.k9.controller

import app.cash.turbine.test
import app.k9mail.legacy.mailstore.ListenableMessageStore
import app.k9mail.legacy.mailstore.MessageStoreManager
import app.k9mail.legacy.message.controller.MessageCounts
import app.k9mail.legacy.message.controller.MessagingControllerRegistry
import app.k9mail.legacy.message.controller.MessagingListener
import app.k9mail.legacy.message.controller.SimpleMessagingListener
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.fsck.k9.FakeLegacyAccount
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.thunderbird.account.fake.FakeAccountData.ACCOUNT_ID
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.android.account.fake.FakeLegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.AccountFolderSettings
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.UnifiedFolderSettings
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.feature.search.legacy.SearchConditionTreeNode
import net.thunderbird.feature.search.legacy.api.MessageSearchField
import net.thunderbird.feature.search.legacy.api.SearchAttribute
import net.thunderbird.feature.search.legacy.api.SearchCondition
import net.thunderbird.legacy.core.mailstore.folder.FakeOutboxFolderManager
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

private const val UNREAD_COUNT = 2
private const val STARRED_COUNT = 3

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMessageCountsProviderTest {

    private val account = FakeLegacyAccount.create(id = ACCOUNT_ID)
    private val accountManager = mock<LegacyAccountManager> {
        on { findById(ACCOUNT_ID) } doReturn account
        on { findAll() } doReturn listOf(account)
        on { observeAll() } doReturn flowOf(listOf(account))
    }
    private val messageStore = mock<ListenableMessageStore> {
        on {
            getUnreadMessageCount(
                anyOrNull<SearchConditionTreeNode>(),
            )
        } doReturn UNREAD_COUNT
        on { getStarredMessageCount(anyOrNull()) } doReturn STARRED_COUNT
    }
    private val messageStoreManager = mock<MessageStoreManager> {
        on { getMessageStore(ACCOUNT_ID) } doReturn messageStore
    }

    private val messagingControllerRegistry = mock<MessagingControllerRegistry> {}

    private val messageCountsProvider = DefaultMessageCountsProvider(
        accountManager = accountManager,
        messageStoreManager = messageStoreManager,
        messagingControllerRegistry = messagingControllerRegistry,
        outboxFolderManager = FakeOutboxFolderManager(),
        logger = TestLogger(),
    )

    @Test
    fun `getMessageCounts() should return zero counts for a removed account`() {
        // Arrange
        val messageCountsProvider = DefaultMessageCountsProvider(
            accountManager = FakeLegacyAccountManager(),
            messageStoreManager = messageStoreManager,
            messagingControllerRegistry = messagingControllerRegistry,
            outboxFolderManager = FakeOutboxFolderManager(),
            logger = TestLogger(),
        )

        // Act
        val messageCounts = messageCountsProvider.getMessageCounts(ACCOUNT_ID)

        // Assert
        assertThat(messageCounts).isEqualTo(MessageCounts(unread = 0, starred = 0))
    }

    @Test
    fun `getMessageCounts() for a unified search should count each account's own folder`() {
        // Arrange
        val firstInboxFolderId = FolderIdFactory.create()
        val secondInboxFolderId = FolderIdFactory.create()
        val firstAccount = FakeLegacyAccount.create(id = AccountIdFactory.create())
            .copy(inboxFolderId = firstInboxFolderId)
        val secondAccount = FakeLegacyAccount.create(id = AccountIdFactory.create())
            .copy(inboxFolderId = secondInboxFolderId)
        val accountWithoutInbox = FakeLegacyAccount.create(id = AccountIdFactory.create()).copy(inboxFolderId = null)
        val recordedConditions = mutableMapOf<AccountId, String>()
        val messageStoreManager = mock<MessageStoreManager> {
            on { getMessageStore(any<AccountId>()) } doAnswer { invocation ->
                val accountId = invocation.getArgument<AccountId>(0)
                mock<ListenableMessageStore> {
                    on { getUnreadMessageCount(anyOrNull<SearchConditionTreeNode>()) } doAnswer {
                        recordedConditions[accountId] = it.getArgument<SearchConditionTreeNode?>(0).toString()
                        1
                    }
                }
            }
        }
        val messageCountsProvider = DefaultMessageCountsProvider(
            accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount, accountWithoutInbox)),
            messageStoreManager = messageStoreManager,
            messagingControllerRegistry = messagingControllerRegistry,
            outboxFolderManager = FakeOutboxFolderManager(),
            logger = TestLogger(),
        )

        // Act
        val result = messageCountsProvider.getMessageCounts(LocalMessageSearch.createUnifiedSearch(FolderRole.INBOX))

        // Assert
        assertThat(result.unread).isEqualTo(2)
        assertThat(recordedConditions).isEqualTo(
            mapOf(
                firstAccount.id to folderCondition(firstInboxFolderId).toString(),
                secondAccount.id to folderCondition(secondInboxFolderId).toString(),
            ),
        )
    }

    @Test
    fun `getMessageCounts() without any special folders`() {
        val accountWithoutSpecialFolders = account.copy(
            inboxFolderId = null,
            trashFolderId = null,
            draftsFolderId = null,
            spamFolderId = null,
            sentFolderId = null,
        )
        val accountManager = mock<LegacyAccountManager> {
            on { findById(ACCOUNT_ID) } doReturn accountWithoutSpecialFolders
            on { findAll() } doReturn listOf(accountWithoutSpecialFolders)
        }
        val messageCountsProvider = DefaultMessageCountsProvider(
            accountManager = accountManager,
            messageStoreManager = messageStoreManager,
            messagingControllerRegistry = messagingControllerRegistry,
            outboxFolderManager = FakeOutboxFolderManager(),
            logger = TestLogger(),
        )

        val messageCounts = messageCountsProvider.getMessageCounts(ACCOUNT_ID)

        assertThat(messageCounts.unread).isEqualTo(UNREAD_COUNT)
        assertThat(messageCounts.starred).isEqualTo(STARRED_COUNT)
    }

    @Test
    fun `getMessageCountsFlow should emit for every change`() = runTest {
        var currentListener: SimpleMessagingListener? = null
        val registry = object : MessagingControllerRegistry {
            override fun addListener(listener: MessagingListener) {
                currentListener = listener as SimpleMessagingListener
            }

            override fun removeListener(listener: MessagingListener) {
                currentListener = null
            }
        }
        var currentCount = 0
        val messageStore = mock<ListenableMessageStore> {
            on {
                getUnreadMessageCount(
                    anyOrNull<SearchConditionTreeNode>(),
                )
            } doAnswer { currentCount }
            on { getStarredMessageCount(anyOrNull()) } doAnswer { currentCount }
        }
        val messageStoreManager = mock<MessageStoreManager> {
            on { getMessageStore(ACCOUNT_ID) } doReturn messageStore
        }
        val testSubject = DefaultMessageCountsProvider(
            accountManager = accountManager,
            messageStoreManager = messageStoreManager,
            messagingControllerRegistry = registry,
            outboxFolderManager = FakeOutboxFolderManager(),
            logger = TestLogger(),
            coroutineContext = UnconfinedTestDispatcher(testScheduler),
        )
        val search = LocalMessageSearch().apply {
            addAccountId(ACCOUNT_ID)
        }

        testSubject.getMessageCountsFlow(search).test {
            assertThat(awaitItem()).isEqualTo(MessageCounts(0, 0))
            currentCount = 1
            currentListener?.folderStatusChanged(ACCOUNT_ID, FolderIdFactory.create())
            testScheduler.advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(MessageCounts(1, 1))
            currentCount = 2
            currentListener?.folderStatusChanged(ACCOUNT_ID, FolderIdFactory.create())
            testScheduler.advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(MessageCounts(2, 2))
        }
    }

    @Test
    fun `getMessageCountsFlow should emit new counts when an account is left out of the unified folders`() = runTest {
        // Arrange
        val firstAccount = FakeLegacyAccount.create(id = AccountIdFactory.create())
            .copy(inboxFolderId = FolderIdFactory.create())
        val secondAccount = FakeLegacyAccount.create(id = AccountIdFactory.create())
            .copy(inboxFolderId = FolderIdFactory.create())
        val accountManager = FakeLegacyAccountManager(listOf(firstAccount, secondAccount))
        val testSubject = createFlowTestSubject(accountManager)

        testSubject.getMessageCountsFlow(LocalMessageSearch.createUnifiedSearch(FolderRole.INBOX)).test {
            assertThat(awaitItem()).isEqualTo(MessageCounts(unread = 2 * UNREAD_COUNT, starred = 2 * STARRED_COUNT))

            // Act
            accountManager.updateSync(secondAccount.id) {
                it.copy(folderSettings = AccountFolderSettings(UnifiedFolderSettings(isAccountIncluded = false)))
            }
            testScheduler.advanceUntilIdle()

            // Assert
            assertThat(awaitItem()).isEqualTo(MessageCounts(unread = UNREAD_COUNT, starred = STARRED_COUNT))
        }
    }

    @Test
    fun `getMessageCountsFlow should not recount for account changes that don't affect the counted folders`() =
        runTest {
            // Arrange
            var countQueries = 0
            val messageStore = mock<ListenableMessageStore> {
                on { getUnreadMessageCount(anyOrNull<SearchConditionTreeNode>()) } doAnswer {
                    countQueries++
                    UNREAD_COUNT
                }
                on { getStarredMessageCount(anyOrNull()) } doReturn STARRED_COUNT
            }
            val firstAccount = FakeLegacyAccount.create(id = AccountIdFactory.create())
                .copy(inboxFolderId = FolderIdFactory.create())
            val accountManager = FakeLegacyAccountManager(listOf(firstAccount))
            val testSubject = createFlowTestSubject(accountManager, messageStore)

            testSubject.getMessageCountsFlow(LocalMessageSearch.createUnifiedSearch(FolderRole.INBOX)).test {
                assertThat(awaitItem()).isEqualTo(MessageCounts(unread = UNREAD_COUNT, starred = STARRED_COUNT))
                val initialCountQueries = countQueries

                // Act
                accountManager.updateSync(firstAccount.id) { it.copy(lastSyncTime = 1_700_000_000_000L) }
                testScheduler.advanceUntilIdle()

                // Assert
                assertThat(countQueries).isEqualTo(initialCountQueries)
                expectNoEvents()
            }
        }

    private fun TestScope.createFlowTestSubject(
        accountManager: LegacyAccountManager,
        messageStore: ListenableMessageStore = this@DefaultMessageCountsProviderTest.messageStore,
    ): DefaultMessageCountsProvider {
        val messageStoreManager = mock<MessageStoreManager> {
            on { getMessageStore(any<AccountId>()) } doReturn messageStore
        }
        return DefaultMessageCountsProvider(
            accountManager = accountManager,
            messageStoreManager = messageStoreManager,
            messagingControllerRegistry = messagingControllerRegistry,
            outboxFolderManager = FakeOutboxFolderManager(),
            logger = TestLogger(),
            coroutineContext = UnconfinedTestDispatcher(testScheduler),
        )
    }

    private fun folderCondition(folderId: FolderId) =
        SearchCondition(
            MessageSearchField.FOLDER,
            SearchAttribute.EQUALS,
            folderId.toString(),
        )
}
