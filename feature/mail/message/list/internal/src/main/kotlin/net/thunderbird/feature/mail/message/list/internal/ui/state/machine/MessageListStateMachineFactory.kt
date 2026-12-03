package net.thunderbird.feature.mail.message.list.internal.ui.state.machine

import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.preference.debugging.DebuggingSettingsPreferenceManager
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent

internal class MessageListStateMachineFactory(
    private val logger: Logger,
    private val clock: Clock,
    private val debuggingSettingsPreferenceManager: DebuggingSettingsPreferenceManager,
) {
    fun create(
        scope: CoroutineScope,
        dispatch: (MessageListEvent) -> Unit,
        dispatchUiEffect: (MessageListEffect) -> Unit,
    ): MessageListStateMachine =
        MessageListStateMachine(
            logger = logger,
            clock = clock,
            scope = scope,
            dispatch = dispatch,
            dispatchUiEffect = dispatchUiEffect,
            debuggingSettingsPreferenceManager = debuggingSettingsPreferenceManager,
        )
}
