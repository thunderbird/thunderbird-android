package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.legacy.LoadMessagesLegacySideEffect
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.legacy.LegacyMessageListBridge
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

internal class LoadMessagesLegacySideEffectFactory(
    private val logger: Logger,
    private val legacyBridge: LegacyMessageListBridge,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = LoadMessagesLegacySideEffect(
        scope = scope,
        logger = logger,
        legacyBridge = legacyBridge,
        dispatch = dispatch,
    )
}
