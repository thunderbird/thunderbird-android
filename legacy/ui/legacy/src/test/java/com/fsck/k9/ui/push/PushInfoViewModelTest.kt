package com.fsck.k9.ui.push

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.fsck.k9.ui.push.PushInfoContract.Effect
import com.fsck.k9.ui.push.PushInfoContract.Event
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import net.thunderbird.core.common.provider.AppNameProvider

class PushInfoViewModelTest {

    @Test
    fun `initial state exposes app name and notification channel visibility on Android O+`() {
        val viewModel = createViewModel(
            appName = "Thunderbird",
            supportsNotificationChannels = true,
        )

        val state = viewModel.state.value
        assertThat(state.appName).isEqualTo("Thunderbird")
        assertThat(state.isConfigureNotificationVisible).isTrue()
        assertThat(state.isDisablePushEnabled).isTrue()
    }

    @Test
    fun `initial state hides configure notification action below Android O`() {
        val viewModel = createViewModel(
            appName = "K-9 Mail",
            supportsNotificationChannels = false,
        )

        val state = viewModel.state.value
        assertThat(state.appName).isEqualTo("K-9 Mail")
        assertThat(state.isConfigureNotificationVisible).isFalse()
        assertThat(state.isDisablePushEnabled).isTrue()
    }

    @Test
    fun `onCloseClick emits Close effect`() = runTest {
        val viewModel = createViewModel()

        viewModel.effect.test {
            viewModel.event(Event.OnCloseClick)

            assertThat(awaitItem()).isEqualTo(Effect.Close)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onLearnMoreClick emits OpenLearnMore effect with support url`() = runTest {
        val viewModel = createViewModel()

        viewModel.effect.test {
            viewModel.event(Event.OnLearnMoreClick)

            assertThat(awaitItem()).isEqualTo(Effect.OpenLearnMore(LEARN_MORE_URL))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onConfigureNotificationClick emits OpenNotificationSettings effect with push channel id`() = runTest {
        val viewModel = createViewModel(pushChannelId = "push_channel_123")

        viewModel.effect.test {
            viewModel.event(Event.OnConfigureNotificationClick)

            assertThat(awaitItem()).isEqualTo(Effect.OpenNotificationSettings("push_channel_123"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onDisablePushClick disables button and invokes disablePush once`() {
        var disablePushCalls = 0
        val viewModel = createViewModel(
            disablePush = { disablePushCalls++ },
        )

        viewModel.event(Event.OnDisablePushClick)

        assertThat(viewModel.state.value.isDisablePushEnabled).isFalse()
        assertThat(disablePushCalls).isEqualTo(1)

        viewModel.event(Event.OnDisablePushClick)

        assertThat(viewModel.state.value.isDisablePushEnabled).isFalse()
        assertThat(disablePushCalls).isEqualTo(1)
    }

    private fun createViewModel(
        appName: String = "Thunderbird",
        pushChannelId: String = "push",
        disablePush: () -> Unit = {},
        supportsNotificationChannels: Boolean = true,
    ): PushInfoViewModel {
        return PushInfoViewModel(
            appNameProvider = object : AppNameProvider {
                override val appName: String = appName
            },
            pushChannelId = pushChannelId,
            disablePush = disablePush,
            supportsNotificationChannels = supportsNotificationChannels,
        )
    }
}
