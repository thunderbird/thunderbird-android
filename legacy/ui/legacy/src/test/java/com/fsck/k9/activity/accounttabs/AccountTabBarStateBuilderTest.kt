package com.fsck.k9.activity.accounttabs

import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import org.junit.Test

class AccountTabBarStateBuilderTest {

    private val defaultVisibility = AccountTabVisibilityContext(
        isDrawerEnabled = true,
        isMessageViewMode = false,
        isAdditionalMessageListDisplayed = false,
        isSearchExpanded = false,
        isInActionMode = false,
    )

    private val qqAccountId = AccountIdFactory.of("11111111-1111-1111-1111-111111111111")
    private val gmailAccountId = AccountIdFactory.of("22222222-2222-2222-2222-222222222222")

    private val qqAccount = AccountTabSource(
        uuid = qqAccountId.toString(),
        customName = "1234567890@qq.com",
        email = "1234567890@qq.com",
        chipColor = 0xFF1E88E5.toInt(),
        unreadCount = 5,
    )

    private val gmailAccount = AccountTabSource(
        uuid = gmailAccountId.toString(),
        customName = "alice@gmail.com",
        email = "alice@gmail.com",
        chipColor = 0xFFE53935.toInt(),
        unreadCount = 12,
    )

    @Test
    fun `formatUnreadBadge handles zero, normal, and overflow counts`() {
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(-3)).isNull()
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(0)).isNull()
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(1)).isEqualTo("1")
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(99)).isEqualTo("99")
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(100)).isEqualTo("99+")
        assertThat(AccountTabBarStateBuilder.formatUnreadBadge(520)).isEqualTo("99+")
    }

    @Test
    fun `two accounts include unified tab first with summed unread count and unified selected`() {
        val unifiedSearch = LocalMessageSearch.createUnifiedSearch(FolderRole.INBOX)

        val state = AccountTabBarStateBuilder.build(
            accounts = listOf(qqAccount, gmailAccount),
            search = unifiedSearch,
            currentAccountUuid = qqAccount.uuid,
            isShowUnifiedInbox = true,
            visibility = defaultVisibility,
            unifiedTabLabel = "All",
            unifiedTabContentDescription = "Unified Inbox",
        )

        assertThat(state.isVisible).isTrue()
        assertThat(state.showAddAccountAction).isTrue()
        assertThat(state.tabs).hasSize(3)

        assertThat(state.tabs[0].id).isEqualTo(AccountTabId.UnifiedInbox)
        assertThat(state.tabs[0].label).isEqualTo("All")
        assertThat(state.tabs[0].unreadCount).isEqualTo(17)
        assertThat(state.tabs[0].isSelected).isTrue()
        assertThat(state.tabs[0].accentColor).isNull()

        assertThat(state.tabs[1].id).isEqualTo(AccountTabId.Account(qqAccount.uuid))
        assertThat(state.tabs[1].label).isEqualTo("QQ")
        assertThat(state.tabs[1].unreadCount).isEqualTo(5)
        assertThat(state.tabs[1].isSelected).isFalse()

        assertThat(state.tabs[2].id).isEqualTo(AccountTabId.Account(gmailAccount.uuid))
        assertThat(state.tabs[2].label).isEqualTo("Gmail")
        assertThat(state.tabs[2].unreadCount).isEqualTo(12)
        assertThat(state.tabs[2].isSelected).isFalse()
    }

    @Test
    fun `single-account search selects matching account tab`() {
        val gmailSearch = LocalMessageSearch().apply {
            addAccountId(gmailAccountId)
            addAllowedFolder(42L)
        }

        val state = AccountTabBarStateBuilder.build(
            accounts = listOf(qqAccount, gmailAccount),
            search = gmailSearch,
            currentAccountUuid = gmailAccount.uuid,
            isShowUnifiedInbox = true,
            visibility = defaultVisibility,
            unifiedTabLabel = "All",
            unifiedTabContentDescription = "Unified Inbox",
        )

        assertThat(state.tabs[0].isSelected).isFalse()
        assertThat(state.tabs[1].isSelected).isFalse()
        assertThat(state.tabs[2].isSelected).isTrue()
    }

    @Test
    fun `single account without unified inbox omits unified tab but stays visible`() {
        val qqSearch = LocalMessageSearch().apply {
            addAccountId(qqAccountId)
        }

        val state = AccountTabBarStateBuilder.build(
            accounts = listOf(qqAccount),
            search = qqSearch,
            currentAccountUuid = qqAccount.uuid,
            isShowUnifiedInbox = false,
            visibility = defaultVisibility,
            unifiedTabLabel = "All",
            unifiedTabContentDescription = "Unified Inbox",
        )

        assertThat(state.isVisible).isTrue()
        assertThat(state.tabs).hasSize(1)
        assertThat(state.tabs[0].id).isEqualTo(AccountTabId.Account(qqAccount.uuid))
        assertThat(state.tabs[0].isSelected).isTrue()
    }

    @Test
    fun `multiple accounts with unified inbox disabled omits unified tab`() {
        val qqSearch = LocalMessageSearch().apply {
            addAccountId(qqAccountId)
        }

        val state = AccountTabBarStateBuilder.build(
            accounts = listOf(qqAccount, gmailAccount),
            search = qqSearch,
            currentAccountUuid = qqAccount.uuid,
            isShowUnifiedInbox = false,
            visibility = defaultVisibility,
            unifiedTabLabel = "All",
            unifiedTabContentDescription = "Unified Inbox",
        )

        assertThat(state.isVisible).isTrue()
        assertThat(state.tabs).hasSize(2)
        assertThat(state.tabs[0].id).isEqualTo(AccountTabId.Account(qqAccount.uuid))
        assertThat(state.tabs[0].isSelected).isTrue()
        assertThat(state.tabs[1].id).isEqualTo(AccountTabId.Account(gmailAccount.uuid))
        assertThat(state.tabs[1].isSelected).isFalse()
    }

    @Test
    fun `tab bar hides in message view, search mode, action mode, thread backstack, and search activity`() {
        val hiddenContexts = listOf(
            defaultVisibility.copy(isDrawerEnabled = false),
            defaultVisibility.copy(isMessageViewMode = true),
            defaultVisibility.copy(isAdditionalMessageListDisplayed = true),
            defaultVisibility.copy(isSearchExpanded = true),
            defaultVisibility.copy(isInActionMode = true),
        )

        for (context in hiddenContexts) {
            val state = AccountTabBarStateBuilder.build(
                accounts = listOf(qqAccount, gmailAccount),
                search = null,
                currentAccountUuid = qqAccount.uuid,
                isShowUnifiedInbox = true,
                visibility = context,
                unifiedTabLabel = "All",
                unifiedTabContentDescription = "Unified Inbox",
            )
            assertThat(state.isVisible).isFalse()
            assertThat(state.tabs).isEmpty()
        }
    }

    @Test
    fun `tab bar hides when there are no accounts`() {
        val state = AccountTabBarStateBuilder.build(
            accounts = emptyList(),
            search = null,
            currentAccountUuid = null,
            isShowUnifiedInbox = false,
            visibility = defaultVisibility,
            unifiedTabLabel = "All",
            unifiedTabContentDescription = "Unified Inbox",
        )

        assertThat(state.isVisible).isFalse()
        assertThat(state.tabs).isEmpty()
    }
}
