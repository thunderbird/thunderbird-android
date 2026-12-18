package com.fsck.k9.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import net.thunderbird.feature.account.AccountId

private const val SWAP_HYSTERESIS_PX = 8f

internal data class AccountReorderVisibleItem(
    val key: String,
    val offset: Int,
    val size: Int,
)

internal class SettingsAccountReorderController(
    initialAccounts: List<AccountItem>,
    private val onAccountMoved: (AccountId, Int) -> Unit,
) {
    private val renderedAccounts = mutableStateListOf<AccountItem>()

    var draggedAccountId by mutableStateOf<AccountId?>(null)
        private set

    var draggedOffsetY by mutableFloatStateOf(0f)
        private set

    private var dragStartIndex = -1
    private var lastSyncedAccounts: List<AccountItem>? = null

    val items: List<AccountItem>
        get() = renderedAccounts

    init {
        setAccounts(initialAccounts)
    }

    fun setAccounts(accounts: List<AccountItem>) {
        if (draggedAccountId != null || accounts == lastSyncedAccounts) return
        lastSyncedAccounts = accounts.toList()
        renderedAccounts.clear()
        renderedAccounts.addAll(accounts)
    }

    fun startDrag(accountId: AccountId) {
        if (renderedAccounts.size <= 1) return
        val index = renderedAccounts.indexOfFirst { it.id == accountId }
        if (index == -1) return
        draggedAccountId = accountId
        draggedOffsetY = 0f
        dragStartIndex = index
    }

    fun dragBy(deltaY: Float, visibleItems: List<AccountReorderVisibleItem>) {
        val accountId = draggedAccountId ?: return
        draggedOffsetY += deltaY

        val key = accountItemKey(accountId)
        val fromIndex = renderedAccounts.indexOfFirst { it.id == accountId }
        val draggedItem = visibleItems.firstOrNull { it.key == key }
        if (fromIndex == -1 || draggedItem == null) return

        val swapTarget = when {
            deltaY > 0f -> findDownwardSwap(fromIndex, draggedItem, visibleItems)
            deltaY < 0f -> findUpwardSwap(fromIndex, draggedItem, visibleItems)
            else -> null
        }

        if (swapTarget != null && moveAccount(from = fromIndex, to = swapTarget.toIndex)) {
            draggedOffsetY += swapTarget.offsetCompensation
        }
    }

    fun endDrag() {
        val accountId = draggedAccountId
        val startIndex = dragStartIndex
        val endIndex = if (accountId != null) {
            renderedAccounts.indexOfFirst { it.id == accountId }
        } else {
            -1
        }

        draggedAccountId = null
        draggedOffsetY = 0f
        dragStartIndex = -1

        val hasMoved = startIndex != -1 && endIndex != -1 && startIndex != endIndex
        if (accountId != null && hasMoved) {
            onAccountMoved(accountId, endIndex)
        }
    }

    fun canMove(accountId: AccountId, delta: Int): Boolean {
        val from = renderedAccounts.indexOfFirst { it.id == accountId }
        if (from == -1) return false
        val to = from + delta
        return to in renderedAccounts.indices && from != to
    }

    fun moveByStep(accountId: AccountId, delta: Int): Boolean {
        val from = renderedAccounts.indexOfFirst { it.id == accountId }
        val to = from + delta
        if (from == -1 || !moveAccount(from = from, to = to)) return false
        onAccountMoved(accountId, to)
        return true
    }

    private fun moveAccount(from: Int, to: Int): Boolean {
        if (from !in renderedAccounts.indices || to !in renderedAccounts.indices || from == to) {
            return false
        }
        renderedAccounts.add(to, renderedAccounts.removeAt(from))
        return true
    }

    private fun findDownwardSwap(
        fromIndex: Int,
        draggedItem: AccountReorderVisibleItem,
        visibleItems: List<AccountReorderVisibleItem>,
    ): SwapTarget? {
        val nextAccount = renderedAccounts.getOrNull(fromIndex + 1)
        val nextItem = nextAccount?.let { account ->
            visibleItems.firstOrNull { it.key == accountItemKey(account.id) }
        }
        return nextItem
            ?.takeIf {
                val draggedBottom = draggedItem.offset + draggedItem.size + draggedOffsetY
                val nextThreshold = it.offset + (it.size / 2f)
                draggedBottom >= nextThreshold + SWAP_HYSTERESIS_PX
            }
            ?.let {
                SwapTarget(toIndex = fromIndex + 1, offsetCompensation = -it.size.toFloat())
            }
    }

    private fun findUpwardSwap(
        fromIndex: Int,
        draggedItem: AccountReorderVisibleItem,
        visibleItems: List<AccountReorderVisibleItem>,
    ): SwapTarget? {
        val previousAccount = renderedAccounts.getOrNull(fromIndex - 1)
        val previousItem = previousAccount?.let { account ->
            visibleItems.firstOrNull { it.key == accountItemKey(account.id) }
        }
        return previousItem
            ?.takeIf {
                val draggedTop = draggedItem.offset + draggedOffsetY
                val previousThreshold = it.offset + (it.size / 2f)
                draggedTop <= previousThreshold - SWAP_HYSTERESIS_PX
            }
            ?.let {
                SwapTarget(toIndex = fromIndex - 1, offsetCompensation = it.size.toFloat())
            }
    }

    private data class SwapTarget(
        val toIndex: Int,
        val offsetCompensation: Float,
    )

    companion object {
        fun accountItemKey(accountId: AccountId): String = "account:$accountId"
    }
}
