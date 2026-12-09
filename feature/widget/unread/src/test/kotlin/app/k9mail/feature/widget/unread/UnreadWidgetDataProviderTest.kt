package app.k9mail.feature.widget.unread

import android.content.Context
import app.k9mail.legacy.message.controller.MessageCounts
import app.k9mail.legacy.message.controller.MessageCountsProvider
import app.k9mail.legacy.ui.folder.FolderNameFormatter
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.fsck.k9.CoreResourceProvider
import com.fsck.k9.ui.messagelist.DefaultFolderProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.UnifiedAccountId
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderType
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.Folder
import net.thunderbird.feature.mail.folder.api.FolderServerId
import net.thunderbird.feature.mail.folder.api.data.FolderError
import net.thunderbird.feature.mail.folder.api.data.repository.FolderQueryRepository
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.feature.search.legacy.SearchAccount
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.dsl.module
import org.koin.test.AutoCloseKoinTest
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class UnreadWidgetDataProviderTest : AutoCloseKoinTest() {
    private val context: Context = RuntimeEnvironment.getApplication()

    private val accountId = AccountIdFactory.create()
    private val account = createAccount(accountId)
    private val accountManager = createAccountManager()
    private val messageCountsProvider = createMessageCountsProvider()
    private val defaultFolderStrategy = createDefaultFolderStrategy()
    private val folderQueryRepository = createFolderQueryRepository()
    private val folderNameFormatter = createFolderNameFormatter()
    private val coreResourceProvider = createCoreResourceProvider()
    private val provider = UnreadWidgetDataProvider(
        context,
        accountManager,
        messageCountsProvider,
        defaultFolderStrategy,
        folderQueryRepository,
        folderNameFormatter,
        coreResourceProvider,
        logger = TestLogger(),
    )

    @Before
    fun setUp() {
        startKoin {
            modules(
                module {
                    factory<CoreResourceProvider> { FakeCoreResourceProvider() }
                },
            )
        }
    }

    @Test
    fun unifiedFoldersSearch() = runTest {
        val configuration = UnreadWidgetConfiguration(
            appWidgetId = 1,
            accountId = UnifiedAccountId,
            folderId = null,
        )

        val widgetData = provider.loadUnreadWidgetData(configuration)

        with(widgetData!!) {
            assertThat(title).isEqualTo("Unified Inbox")
            assertThat(unreadCount).isEqualTo(SEARCH_ACCOUNT_UNREAD_COUNT)
        }
    }

    @Test
    fun regularSearch() = runTest {
        val configuration = UnreadWidgetConfiguration(
            appWidgetId = 3,
            accountId = ACCOUNT_ID,
            folderId = null,
        )

        val widgetData = provider.loadUnreadWidgetData(configuration)

        with(widgetData!!) {
            assertThat(title).isEqualTo(ACCOUNT_NAME)
            assertThat(unreadCount).isEqualTo(ACCOUNT_UNREAD_COUNT)
        }
    }

    @Test
    fun folder() = runTest {
        val configuration = UnreadWidgetConfiguration(
            appWidgetId = 4,
            accountId = ACCOUNT_ID,
            folderId = FOLDER_DOMAIN_ID,
        )

        val widgetData = provider.loadUnreadWidgetData(configuration)

        with(widgetData!!) {
            assertThat(title).isEqualTo("$ACCOUNT_NAME - $LOCALIZED_FOLDER_NAME")
            assertThat(unreadCount).isEqualTo(FOLDER_UNREAD_COUNT)
        }
    }

    @Test
    fun nonExistentAccount_shouldReturnNull() = runTest {
        val nonExistentAccountId = AccountIdFactory.create()
        val configuration = UnreadWidgetConfiguration(
            appWidgetId = 3,
            accountId = nonExistentAccountId,
            folderId = null,
        )

        val widgetData = provider.loadUnreadWidgetData(configuration)

        assertThat(widgetData).isNull()
    }

    private fun createAccount(accountId: AccountId): LegacyAccount = mock {
        on { id } doReturn accountId
        on { name } doReturn ACCOUNT_NAME
        on { profile } doReturn ProfileDto(
            id = accountId,
            name = ACCOUNT_NAME,
            color = 0,
            avatar = AvatarDto(
                accountId = accountId,
                avatarType = AvatarTypeDto.MONOGRAM,
                avatarMonogram = "A",
                avatarImageUri = null,
                avatarIconName = null,
            ),
        )
    }

    private fun createAccountManager(): LegacyAccountManager = mock {
        on { findById(ACCOUNT_ID) } doReturn account
    }

    private fun createMessageCountsProvider() = object : MessageCountsProvider {
        override fun getMessageCounts(accountId: AccountId): MessageCounts {
            return MessageCounts(unread = ACCOUNT_UNREAD_COUNT, starred = 0)
        }

        override fun getMessageCounts(searchAccount: SearchAccount): MessageCounts {
            return MessageCounts(unread = SEARCH_ACCOUNT_UNREAD_COUNT, starred = 0)
        }

        override fun getMessageCounts(search: LocalMessageSearch): MessageCounts {
            throw UnsupportedOperationException()
        }

        override fun getMessageCountsFlow(search: LocalMessageSearch): Flow<MessageCounts> {
            throw UnsupportedOperationException()
        }

        override fun getUnreadMessageCount(accountId: AccountId, folderId: FolderId): Int {
            return FOLDER_UNREAD_COUNT
        }
    }

    private fun createDefaultFolderStrategy(): DefaultFolderProvider = mock {
        on { getDefaultFolder(accountId) } doReturn FOLDER_ID
    }

    private fun createFolderQueryRepository(): FolderQueryRepository = object : FolderQueryRepository {
        override suspend fun findById(accountId: AccountId, folderId: FolderId): Outcome<Folder?, FolderError> {
            val folder = FOLDER.takeIf { accountId == account.id && folderId == FOLDER_DOMAIN_ID }
            return Outcome.success(folder)
        }

        override suspend fun findFolderServerIdById(
            accountId: AccountId,
            folderId: FolderId,
        ): Outcome<FolderServerId?, FolderError> = Outcome.success(null)

        override suspend fun findIdByServerId(
            accountId: AccountId,
            folderServerId: FolderServerId,
        ): Outcome<FolderId?, FolderError> = Outcome.success(null)

        override suspend fun isPresent(accountId: AccountId, folderId: FolderId): Boolean = false
    }

    private fun createFolderNameFormatter(): FolderNameFormatter = mock {
        on { displayName(FOLDER) } doReturn LOCALIZED_FOLDER_NAME
    }

    private fun createCoreResourceProvider(): CoreResourceProvider = mock {
        on { unifiedInboxTitle() } doReturn UNIFIED_INBOX_TITLE
        on { unifiedInboxDetail() } doReturn UNIFIED_INBOX_DETAIL
    }

    companion object {
        val ACCOUNT_ID = AccountIdFactory.create()
        const val ACCOUNT_NAME = "Test account"
        const val FOLDER_ID = 23L
        val FOLDER_DOMAIN_ID = LegacyFolderIdFactory.of(FOLDER_ID)
        const val SEARCH_ACCOUNT_UNREAD_COUNT = 1
        const val ACCOUNT_UNREAD_COUNT = 2
        const val FOLDER_UNREAD_COUNT = 3
        const val LOCALIZED_FOLDER_NAME = "Posteingang"
        const val UNIFIED_INBOX_TITLE = "Unified Inbox"
        const val UNIFIED_INBOX_DETAIL = "Messages in the inbox of every account"
        val FOLDER = Folder(
            id = FOLDER_DOMAIN_ID,
            name = "INBOX",
            type = FolderType.INBOX,
            isLocalOnly = false,
        )
    }
}
