package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.list.domain.DomainContract
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.LoadSortCriteriaStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

class LoadSortCriteriaStateSideEffectHandlerFactory(
    private val accounts: Set<AccountId>,
    private val logger: Logger,
    private val getSortCriteriaPerAccount: DomainContract.UseCase.GetSortCriteriaPerAccount,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = LoadSortCriteriaStateSideEffectHandler(
        accounts = accounts,
        dispatch = dispatch,
        logger = logger,
        getSortCriteriaPerAccount = getSortCriteriaPerAccount,
    )
}
