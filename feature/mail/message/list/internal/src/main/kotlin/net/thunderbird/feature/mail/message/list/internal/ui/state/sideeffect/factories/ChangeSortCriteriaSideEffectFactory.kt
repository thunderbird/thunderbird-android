package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.mail.message.list.domain.DomainContract
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ChangeSortCriteriaSideEffect
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

internal class ChangeSortCriteriaSideEffectFactory(
    private val logger: Logger,
    private val updateSortCriteria: DomainContract.UseCase.UpdateSortCriteria,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = ChangeSortCriteriaSideEffect(
        dispatch = dispatch,
        logger = logger,
        updateSortCriteria = updateSortCriteria,
    )
}
