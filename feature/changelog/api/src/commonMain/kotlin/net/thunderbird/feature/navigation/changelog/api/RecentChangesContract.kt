package net.thunderbird.feature.navigation.changelog.api

import net.thunderbird.core.ui.contract.mvi.BaseViewModel

/**
 * Contract for the recent changes hint shown by the message list.
 */
interface RecentChangesContract {

    /**
     * The view model the message list injects; implemented in `feature:changelog:internal`.
     */
    abstract class ViewModel : BaseViewModel<State, Event, Effect>(initialState = State())

    data class State(
        val showRecentChangesHint: Boolean = false,
    )

    sealed interface Event {
        data object OnRecentChangesHintDismissed : Event
    }

    sealed interface Effect
}
