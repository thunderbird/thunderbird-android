package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.mail.message.list.domain.DomainContract
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.LoadSwipeActionsStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

internal class LoadSwipeActionsStateSideEffectHandlerFactory(
    private val logger: Logger,
    private val buildSwipeActions: DomainContract.UseCase.BuildSwipeActions,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = LoadSwipeActionsStateSideEffectHandler(
        dispatch = dispatch,
        scope = scope,
        logger = logger,
        buildSwipeActions = buildSwipeActions,
    )
}
