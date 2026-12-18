package net.thunderbird.feature.navigation.changelog.api

import net.thunderbird.core.ui.contract.mvi.BaseViewModel

interface RecentChangesContract {

    abstract class ViewModel : BaseViewModel<State, Event, Effect>(initialState = State())

    data class State(
        val showRecentChangesHint: Boolean = false,
    )

    sealed interface Event {
        data object OnRecentChangesHintDismissed : Event
    }

    sealed interface Effect
}
