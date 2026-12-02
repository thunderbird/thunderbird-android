package app.k9mail.feature.account.setup.ui.options.sync

import app.k9mail.feature.account.setup.domain.entity.EmailCheckFrequency
import app.k9mail.feature.account.setup.domain.entity.EmailDisplayCount
import net.thunderbird.core.ui.contract.mvi.UnidirectionalViewModel

interface SyncOptionsContract {

    interface ViewModel : UnidirectionalViewModel<State, Event, Effect>

    data class State(
        val checkFrequency: EmailCheckFrequency = EmailCheckFrequency.DEFAULT,
        val messageDisplayCount: EmailDisplayCount = EmailDisplayCount.DEFAULT,
        val showNotification: Boolean = true,
    )

    sealed interface Event {
        data class OnCheckFrequencyChanged(val checkFrequency: EmailCheckFrequency) : Event
        data class OnMessageDisplayCountChanged(val messageDisplayCount: EmailDisplayCount) : Event
        data class OnShowNotificationChanged(val showNotification: Boolean) : Event

        /**
         * The result of the POST_NOTIFICATIONS runtime permission request triggered by
         * [Effect.RequestNotificationPermission].
         */
        data class NotificationPermissionResult(val granted: Boolean) : Event

        data object LoadAccountState : Event

        data object OnNextClicked : Event
        data object OnBackClicked : Event
    }

    sealed interface Effect {
        object NavigateNext : Effect
        object NavigateBack : Effect

        /**
         * The notification permission is not granted and the user enabled notifications,
         * so the runtime permission needs to be requested.
         */
        data object RequestNotificationPermission : Effect
    }
}
