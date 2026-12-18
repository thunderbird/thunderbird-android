package com.fsck.k9.ui.push

import androidx.compose.runtime.Stable
import net.thunderbird.core.ui.contract.mvi.UnidirectionalViewModel

interface PushInfoContract {

    interface ViewModel : UnidirectionalViewModel<State, Event, Effect>

    @Stable
    data class State(
        val appName: String = "",
        val isConfigureNotificationVisible: Boolean = false,
        val isDisablePushEnabled: Boolean = true,
    )

    sealed interface Event {
        data object OnCloseClick : Event
        data object OnLearnMoreClick : Event
        data object OnConfigureNotificationClick : Event
        data object OnDisablePushClick : Event
    }

    sealed interface Effect {
        data object Close : Effect
        data class OpenLearnMore(val url: String) : Effect
        data class OpenNotificationSettings(val channelId: String) : Effect
    }

    fun interface DisablePush {
        fun execute()
    }
}
