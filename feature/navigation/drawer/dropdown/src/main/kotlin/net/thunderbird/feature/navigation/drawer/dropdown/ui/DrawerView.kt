package net.thunderbird.feature.navigation.drawer.dropdown.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.navigation.drawer.dropdown.FolderDrawerState
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.Effect
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.Event
import net.thunderbird.feature.navigation.drawer.dropdown.ui.DrawerContract.ViewModel
import org.koin.compose.viewmodel.koinViewModel

@Suppress("LongParameterList")
@Composable
internal fun DrawerView(
    drawerState: FolderDrawerState,
    openAccount: (accountId: AccountId) -> Unit,
    openFolder: (accountId: AccountId, folderId: FolderId) -> Unit,
    openUnifiedFolder: (role: FolderRole) -> Unit,
    openSettings: () -> Unit,
    openAddAccount: () -> Unit,
    closeDrawer: () -> Unit,
    viewModel: ViewModel = koinViewModel<DrawerViewModel>(),
) {
    val (state, dispatch) = viewModel.observe { effect ->
        when (effect) {
            is Effect.OpenAccount -> openAccount(effect.accountId)

            is Effect.OpenFolder -> openFolder(
                effect.accountId,
                effect.folderId,
            )

            is Effect.OpenUnifiedFolder -> openUnifiedFolder(effect.role)

            is Effect.OpenSettings -> openSettings()

            Effect.OpenAddAccount -> openAddAccount()

            Effect.CloseDrawer -> closeDrawer()
        }
    }

    LaunchedEffect(drawerState.selectedAccountId) {
        dispatch(Event.SelectAccount(drawerState.selectedAccountId))
    }

    LaunchedEffect(drawerState.selectedFolderId) {
        dispatch(Event.SelectFolder(drawerState.selectedFolderId))
    }

    DrawerContent(
        state = state.value,
        onEvent = { dispatch(it) },
    )
}
