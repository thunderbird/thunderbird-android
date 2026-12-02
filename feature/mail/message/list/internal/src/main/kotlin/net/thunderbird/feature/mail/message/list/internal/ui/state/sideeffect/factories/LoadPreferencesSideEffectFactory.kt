package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.mail.message.list.domain.DomainContract.UseCase.GetMessageListPreferences
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.LoadPreferencesSideEffect
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

internal class LoadPreferencesSideEffectFactory(
    private val logger: Logger,
    private val getMessageListPreferences: GetMessageListPreferences,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = LoadPreferencesSideEffect(
        scope = scope,
        dispatch = dispatch,
        logger = logger,
        getMessageListPreferences = getMessageListPreferences,
    )
}
