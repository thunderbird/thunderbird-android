package com.fsck.k9.ui.push

import android.os.Build
import com.fsck.k9.ui.push.PushInfoContract.Effect
import com.fsck.k9.ui.push.PushInfoContract.Event
import com.fsck.k9.ui.push.PushInfoContract.State
import net.thunderbird.core.common.provider.AppNameProvider
import net.thunderbird.core.ui.contract.mvi.BaseViewModel

internal const val LEARN_MORE_URL = "https://support.mozilla.org/kb/configure-push-email-thunderbird-android"

internal class PushInfoViewModel(
    appNameProvider: AppNameProvider,
    private val pushChannelId: String,
    private val disablePush: PushInfoContract.DisablePush,
    supportsNotificationChannels: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
) : BaseViewModel<State, Event, Effect>(
    initialState = State(
        appName = appNameProvider.appName,
        isConfigureNotificationVisible = supportsNotificationChannels,
        isDisablePushEnabled = true,
    ),
),
    PushInfoContract.ViewModel {

    override fun event(event: Event) {
        when (event) {
            Event.OnCloseClick -> emitEffect(Effect.Close)
            Event.OnLearnMoreClick -> emitEffect(Effect.OpenLearnMore(LEARN_MORE_URL))
            Event.OnConfigureNotificationClick -> emitEffect(Effect.OpenNotificationSettings(pushChannelId))
            Event.OnDisablePushClick -> handleDisablePush()
        }
    }

    private fun handleDisablePush() {
        if (!state.value.isDisablePushEnabled) {
            return
        }
        updateState { it.copy(isDisablePushEnabled = false) }
        disablePush.execute()
    }
}
