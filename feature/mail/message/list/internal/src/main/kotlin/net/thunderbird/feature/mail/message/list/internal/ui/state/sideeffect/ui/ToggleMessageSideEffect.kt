package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ui

import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.mail.message.list.ui.event.MessageItemEvent
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.MessageListState
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler

internal class ToggleMessageSideEffect(
    logger: Logger,
    dispatch: suspend (MessageListEvent) -> Unit,
) : MessageListStateSideEffectHandler(logger, dispatch) {

    override fun accept(event: MessageListEvent, oldState: MessageListState, newState: MessageListState): Boolean =
        event is MessageItemEvent.OnMessageClick &&
            oldState is MessageListState.SelectingMessages &&
            newState is MessageListState.SelectingMessages

    override suspend fun consume(
        event: MessageListEvent,
        oldState: MessageListState,
        newState: MessageListState,
    ): ConsumeResult {
        val event = event as? MessageItemEvent.OnMessageClick ?: return ConsumeResult.Ignored
        dispatch(MessageItemEvent.ToggleSelectMessages(event.message))
        return ConsumeResult.Consumed
    }
}
