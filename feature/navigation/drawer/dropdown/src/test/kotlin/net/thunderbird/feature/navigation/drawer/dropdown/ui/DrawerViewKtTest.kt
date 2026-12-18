package net.thunderbird.feature.navigation.drawer.dropdown.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.k9mail.core.ui.compose.testing.ComposeTest
import app.k9mail.core.ui.compose.testing.setContentWithTheme
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import net.thunderbird.account.fake.FakeAccountData.ACCOUNT_ID
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.navigation.drawer.dropdown.FolderDrawerState
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.Effect
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.Event
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.State
import net.thunderbird.feature.navigation.drawer.dropdown.ui.fake.FakeDrawerViewModel

internal class DrawerViewKtTest : ComposeTest() {

    @Test
    fun `should delegate effects`() = runTest {
        val initialState = State()
        val viewModel = FakeDrawerViewModel(initialState)
        val counter = Counter()
        val verifyCounter = Counter()

        setContentWithTheme {
            DrawerView(
                drawerState = FolderDrawerState(),
                openAccount = { counter.openAccountCount++ },
                openFolder = { _, _ -> counter.openFolderCount++ },
                openUnifiedFolder = { role -> counter.openedUnifiedFolderRoles += role },
                openSettings = { counter.openSettingsCount++ },
                openAddAccount = { counter.openAddAccountCount++ },
                closeDrawer = { counter.closeDrawerCount++ },
                viewModel = viewModel,
            )
        }

        assertThat(counter).isEqualTo(verifyCounter)

        viewModel.effect(Effect.OpenAccount(FakeData.MAIL_DISPLAY_ACCOUNT.id))

        verifyCounter.openAccountCount++
        assertThat(counter).isEqualTo(verifyCounter)

        verifyCounter.openFolderCount++
        viewModel.effect(
            Effect.OpenFolder(
                accountId = ACCOUNT_ID,
                folderId = FolderIdFactory.create(),
            ),
        )

        verifyCounter.openedUnifiedFolderRoles += FolderRole.SENT
        viewModel.effect(Effect.OpenUnifiedFolder(FolderRole.SENT))

        verifyCounter.openSettingsCount++
        viewModel.effect(Effect.OpenSettings)

        verifyCounter.closeDrawerCount++
        viewModel.effect(Effect.CloseDrawer)

        verifyCounter.openAddAccountCount++
        viewModel.effect(Effect.OpenAddAccount)
    }

    @Test
    fun `should register to drawer state and send events to view model`() = runTest {
        val initialState = State()
        val viewModel = FakeDrawerViewModel(initialState)
        val initialDrawerState = FolderDrawerState()
        val drawerStateFlow = MutableStateFlow(initialDrawerState)

        setContentWithTheme {
            val state = drawerStateFlow.collectAsStateWithLifecycle()

            DrawerView(
                drawerState = state.value,
                openAccount = { },
                openFolder = { _, _ -> },
                openUnifiedFolder = { _ -> },
                openSettings = { },
                openAddAccount = { },
                closeDrawer = { },
                viewModel = viewModel,
            )
        }

        fun verifyDrawerStateChange(drawerState: FolderDrawerState, expectedEvent: Event) {
            composeTestRule.runOnIdle {
                viewModel.events.clear()
                drawerStateFlow.value = drawerState
            }

            composeTestRule.runOnIdle {
                assertThat(viewModel.events).containsExactly(expectedEvent)
            }
        }

        verifyDrawerStateChange(
            initialDrawerState.copy(selectedAccountId = ACCOUNT_ID),
            Event.SelectAccount(accountId = ACCOUNT_ID),
        )
        verifyDrawerStateChange(
            initialDrawerState.copy(selectedAccountId = null),
            Event.SelectAccount(null),
        )
        verifyDrawerStateChange(
            initialDrawerState.copy(selectedFolderId = "1"),
            Event.SelectFolder("1"),
        )
        verifyDrawerStateChange(
            initialDrawerState.copy(selectedFolderId = null),
            Event.SelectFolder(null),
        )
    }

    @Suppress("DataClassShouldBeImmutable")
    private data class Counter(
        var openAccountCount: Int = 0,
        var openFolderCount: Int = 0,
        var openedUnifiedFolderRoles: List<FolderRole> = emptyList(),
        var openSettingsCount: Int = 0,
        var openAddAccountCount: Int = 0,
        var closeDrawerCount: Int = 0,
    )
}
