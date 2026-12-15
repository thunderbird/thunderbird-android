package com.fsck.k9.ui.settings

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.fsck.k9.ui.settings.SettingsContract.AccountItem
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import org.junit.Test

class SettingsAccountReorderControllerTest {

    private val account1 = AccountItem(
        id = AccountIdFactory.of("11111111-1111-4111-8111-111111111111"),
        name = "Personal",
        email = "personal@example.org",
    )
    private val account2 = AccountItem(
        id = AccountIdFactory.of("22222222-2222-4222-8222-222222222222"),
        name = "Work",
        email = "work@example.org",
    )
    private val account3 = AccountItem(
        id = AccountIdFactory.of("33333333-3333-4333-8333-333333333333"),
        name = null,
        email = "minimal@example.org",
    )

    @Test
    fun `dragging account downward swaps order and notifies on drop`() {
        val moves = mutableListOf<Pair<AccountId, Int>>()
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1, account2, account3),
            onAccountMoved = { id, pos -> moves.add(id to pos) },
        )

        testSubject.startDrag(account1.id)
        testSubject.dragBy(
            deltaY = 70f,
            visibleItems = visibleItemsFor(testSubject.items),
        )
        testSubject.endDrag()

        assertThat(testSubject.items).containsExactly(account2, account1, account3)
        assertThat(testSubject.draggedAccountId).isNull()
        assertThat(testSubject.draggedOffsetY).isEqualTo(0f)
        assertThat(moves).containsExactly(account1.id to 1)
    }

    @Test
    fun `dragging account upward swaps order and notifies on drop`() {
        val moves = mutableListOf<Pair<AccountId, Int>>()
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1, account2, account3),
            onAccountMoved = { id, pos -> moves.add(id to pos) },
        )

        testSubject.startDrag(account3.id)
        testSubject.dragBy(
            deltaY = -70f,
            visibleItems = visibleItemsFor(testSubject.items),
        )
        testSubject.endDrag()

        assertThat(testSubject.items).containsExactly(account1, account3, account2)
        assertThat(moves).containsExactly(account3.id to 1)
    }

    @Test
    fun `dropping without crossing threshold does not notify`() {
        val moves = mutableListOf<Pair<AccountId, Int>>()
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1, account2),
            onAccountMoved = { id, pos -> moves.add(id to pos) },
        )

        testSubject.startDrag(account1.id)
        testSubject.dragBy(
            deltaY = 10f,
            visibleItems = visibleItemsFor(testSubject.items),
        )
        testSubject.endDrag()

        assertThat(testSubject.items).containsExactly(account1, account2)
        assertThat(moves.isEmpty()).isTrue()
    }

    @Test
    fun `single account cannot start drag`() {
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1),
            onAccountMoved = { _, _ -> },
        )

        testSubject.startDrag(account1.id)

        assertThat(testSubject.draggedAccountId).isNull()
    }

    @Test
    fun `moveByStep reorders within bounds and notifies`() {
        val moves = mutableListOf<Pair<AccountId, Int>>()
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1, account2, account3),
            onAccountMoved = { id, pos -> moves.add(id to pos) },
        )

        assertThat(testSubject.canMove(account1.id, -1)).isFalse()
        assertThat(testSubject.canMove(account1.id, 1)).isTrue()
        assertThat(testSubject.moveByStep(account1.id, -1)).isFalse()
        assertThat(testSubject.moveByStep(account1.id, 1)).isTrue()

        assertThat(testSubject.items).containsExactly(account2, account1, account3)
        assertThat(moves).containsExactly(account1.id to 1)
    }

    @Test
    fun `setAccounts ignores updates during active drag`() {
        val testSubject = SettingsAccountReorderController(
            initialAccounts = listOf(account1, account2),
            onAccountMoved = { _, _ -> },
        )

        testSubject.startDrag(account1.id)
        testSubject.setAccounts(listOf(account2, account1))

        assertThat(testSubject.items).containsExactly(account1, account2)

        testSubject.endDrag()
        testSubject.setAccounts(listOf(account2, account1))

        assertThat(testSubject.items).containsExactly(account2, account1)
    }

    @Test
    fun `setAccounts preserves reordered items when stale list is replayed after drop`() {
        val initialAccounts = listOf(account1, account2, account3)
        val moves = mutableListOf<Pair<AccountId, Int>>()
        val testSubject = SettingsAccountReorderController(
            initialAccounts = initialAccounts,
            onAccountMoved = { id, pos -> moves.add(id to pos) },
        )

        testSubject.startDrag(account1.id)
        testSubject.dragBy(
            deltaY = 70f,
            visibleItems = visibleItemsFor(testSubject.items),
        )
        testSubject.endDrag()

        // Replaying the unchanged pre-drag list right after drag ends should not snap back.
        testSubject.setAccounts(initialAccounts)
        assertThat(testSubject.items).containsExactly(account2, account1, account3)
        assertThat(moves).containsExactly(account1.id to 1)

        // Once an updated list arrives from state, it should sync cleanly.
        val updatedAccounts = listOf(account2, account1)
        testSubject.setAccounts(updatedAccounts)
        assertThat(testSubject.items).containsExactly(account2, account1)
    }

    private fun visibleItemsFor(items: List<AccountItem>): List<AccountReorderVisibleItem> {
        val itemHeight = 100
        return items.mapIndexed { index, item ->
            AccountReorderVisibleItem(
                key = SettingsAccountReorderController.accountItemKey(item.id),
                offset = index * itemHeight,
                size = itemHeight,
            )
        }
    }
}
