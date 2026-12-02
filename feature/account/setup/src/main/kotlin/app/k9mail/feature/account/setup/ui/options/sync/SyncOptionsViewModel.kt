package app.k9mail.feature.account.setup.ui.options.sync

import app.k9mail.core.android.permissions.Permission
import app.k9mail.core.android.permissions.PermissionChecker
import app.k9mail.core.android.permissions.PermissionState
import app.k9mail.feature.account.common.domain.AccountDomainContract
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.Effect
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.Event
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.State
import app.k9mail.feature.account.setup.ui.options.sync.SyncOptionsContract.ViewModel
import net.thunderbird.core.ui.contract.mvi.BaseViewModel

internal class SyncOptionsViewModel(
    private val accountStateRepository: AccountDomainContract.AccountStateRepository,
    private val permissionChecker: PermissionChecker,
    initialState: State? = null,
) : BaseViewModel<State, Event, Effect>(
    initialState = initialState ?: accountStateRepository.getState().toSyncOptionsState(),
),
    ViewModel {

    override fun event(event: Event) {
        when (event) {
            Event.LoadAccountState -> handleOneTimeEvent(event, ::loadAccountState)

            is Event.OnCheckFrequencyChanged -> updateState {
                it.copy(
                    checkFrequency = event.checkFrequency,
                )
            }

            is Event.OnMessageDisplayCountChanged -> updateState { state ->
                state.copy(
                    messageDisplayCount = event.messageDisplayCount,
                )
            }

            is Event.OnShowNotificationChanged -> handleShowNotificationChanged(event.showNotification)

            is Event.NotificationPermissionResult -> updateState { state ->
                state.copy(
                    showNotification = event.granted,
                )
            }

            Event.OnNextClicked -> submit()

            Event.OnBackClicked -> navigateBack()
        }
    }

    private fun handleShowNotificationChanged(showNotification: Boolean) {
        if (!showNotification || isNotificationPermissionGranted()) {
            updateState { state ->
                state.copy(
                    showNotification = showNotification,
                )
            }
            return
        }

        emitEffect(Effect.RequestNotificationPermission)
    }

    private fun isNotificationPermissionGranted(): Boolean {
        return when (permissionChecker.checkPermission(Permission.Notifications)) {
            PermissionState.Granted, PermissionState.GrantedImplicitly -> true
            PermissionState.Denied -> false
        }
    }

    private fun loadAccountState() {
        updateState {
            accountStateRepository.getState().toSyncOptionsState()
        }
    }

    private fun submit() {
        accountStateRepository.setSyncOptions(state.value.toAccountSyncOptions())
        navigateNext()
    }

    private fun navigateBack() = emitEffect(Effect.NavigateBack)

    private fun navigateNext() = emitEffect(Effect.NavigateNext)
}
