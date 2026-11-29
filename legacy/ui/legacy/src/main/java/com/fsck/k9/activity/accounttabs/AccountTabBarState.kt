package com.fsck.k9.activity.accounttabs

import com.fsck.k9.search.isUnified
import net.thunderbird.feature.search.legacy.LocalMessageSearch

internal sealed interface AccountTabId {
    data object UnifiedInbox : AccountTabId
    data class Account(val accountUuid: String) : AccountTabId
}

internal data class AccountTabSource(
    val uuid: String,
    val customName: String?,
    val email: String,
    val chipColor: Int,
    val unreadCount: Int,
)

internal data class AccountTabItem(
    val id: AccountTabId,
    val label: String,
    val contentDescription: String,
    val accentColor: Int?,
    val unreadCount: Int,
    val isSelected: Boolean,
)

internal data class AccountTabBarUiState(
    val isVisible: Boolean,
    val tabs: List<AccountTabItem>,
    val showAddAccountAction: Boolean,
)

internal data class AccountTabVisibilityContext(
    val isDrawerEnabled: Boolean,
    val isMessageViewMode: Boolean,
    val isAdditionalMessageListDisplayed: Boolean,
    val isSearchExpanded: Boolean,
    val isInActionMode: Boolean,
)

internal object AccountTabBarStateBuilder {

    const val MAX_UNREAD_BADGE_COUNT = 99

    fun formatUnreadBadge(unreadCount: Int): String? {
        return when {
            unreadCount <= 0 -> null
            unreadCount > MAX_UNREAD_BADGE_COUNT -> "${MAX_UNREAD_BADGE_COUNT}+"
            else -> unreadCount.toString()
        }
    }

    fun resolveSelectedTabId(
        search: LocalMessageSearch?,
        currentAccountUuid: String?,
        hasUnifiedTab: Boolean,
        isShowUnifiedInbox: Boolean,
    ): AccountTabId? {
        if (search != null) {
            return when {
                search.isUnified || search.searchAllAccounts() -> {
                    if (hasUnifiedTab) AccountTabId.UnifiedInbox else null
                }
                search.accountIds.size == 1 -> {
                    AccountTabId.Account(search.accountIds.first().toString())
                }
                else -> currentAccountUuid?.let { AccountTabId.Account(it) }
            }
        }

        return if (hasUnifiedTab && isShowUnifiedInbox) {
            AccountTabId.UnifiedInbox
        } else {
            currentAccountUuid?.let { AccountTabId.Account(it) }
        }
    }

    @Suppress("LongParameterList")
    fun build(
        accounts: List<AccountTabSource>,
        search: LocalMessageSearch?,
        currentAccountUuid: String?,
        isShowUnifiedInbox: Boolean,
        visibility: AccountTabVisibilityContext,
        unifiedTabLabel: String,
        unifiedTabContentDescription: String,
        defaultAccountLabel: String = "Mail",
    ): AccountTabBarUiState {
        val isVisible = visibility.isDrawerEnabled &&
            !visibility.isMessageViewMode &&
            !visibility.isAdditionalMessageListDisplayed &&
            !visibility.isSearchExpanded &&
            !visibility.isInActionMode &&
            accounts.isNotEmpty()

        if (!isVisible) {
            return AccountTabBarUiState(
                isVisible = false,
                tabs = emptyList(),
                showAddAccountAction = false,
            )
        }

        val hasUnifiedTab = isShowUnifiedInbox
        val selectedTabId = resolveSelectedTabId(
            search = search,
            currentAccountUuid = currentAccountUuid,
            hasUnifiedTab = hasUnifiedTab,
            isShowUnifiedInbox = isShowUnifiedInbox,
        )
        val labelsByUuid = AccountTabLabelFormatter.formatLabels(
            accounts = accounts,
            fallbackLabel = defaultAccountLabel,
        )

        val tabs = ArrayList<AccountTabItem>(accounts.size + if (hasUnifiedTab) 1 else 0)
        if (hasUnifiedTab) {
            val totalUnread = accounts.sumOf { it.unreadCount.coerceAtLeast(0) }
            tabs.add(
                AccountTabItem(
                    id = AccountTabId.UnifiedInbox,
                    label = unifiedTabLabel,
                    contentDescription = unifiedTabContentDescription,
                    accentColor = null,
                    unreadCount = totalUnread,
                    isSelected = selectedTabId == AccountTabId.UnifiedInbox,
                ),
            )
        }

        for (account in accounts) {
            val tabId = AccountTabId.Account(account.uuid)
            val label = labelsByUuid[account.uuid] ?: account.email
            val description = account.customName?.trim()?.takeIf { it.isNotEmpty() }
                ?: account.email.trim().ifEmpty { label }
            tabs.add(
                AccountTabItem(
                    id = tabId,
                    label = label,
                    contentDescription = description,
                    accentColor = account.chipColor.takeIf { it != 0 },
                    unreadCount = account.unreadCount.coerceAtLeast(0),
                    isSelected = selectedTabId == tabId,
                ),
            )
        }

        return AccountTabBarUiState(
            isVisible = true,
            tabs = tabs,
            showAddAccountAction = true,
        )
    }
}
