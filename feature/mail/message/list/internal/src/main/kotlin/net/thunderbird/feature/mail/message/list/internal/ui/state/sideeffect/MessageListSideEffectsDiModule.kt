package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect

import net.thunderbird.core.common.inject.factoryListOf
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.AllConfigurationsReadySideEffect
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.AllConfigurationsReadySideEffectFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.ChangeSortCriteriaSideEffectFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.LoadFolderInformationSideEffectFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.LoadPreferencesSideEffectFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.LoadSortCriteriaStateSideEffectHandlerFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factories.LoadSwipeActionsStateSideEffectHandlerFactory
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.legacy.LoadMessagesLegacySideEffect
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ui.OpenMessageSideEffect
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ui.SetMessageActiveSideEffect
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.ui.ToggleMessageSideEffect
import net.thunderbird.feature.mail.message.list.ui.MessageListContract
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory
import org.koin.dsl.module

/**
 * Dependency injection module that provides a list of side effect handler factories for the
 * message list feature.
 */
internal val messageListSideEffectsDiModule = module {
    factoryListOf<MessageListStateSideEffectHandlerFactory>(
        {
            LoadPreferencesSideEffectFactory(
                logger = get(),
                getMessageListPreferences = get(),
            )
        },
        {
            LoadSwipeActionsStateSideEffectHandlerFactory(
                logger = get(),
                buildSwipeActions = get(),
            )
        },
        { parameters ->
            val args = parameters.get<MessageListContract.ViewModel.Args>()
            LoadSortCriteriaStateSideEffectHandlerFactory(
                accounts = args.accountIds,
                logger = get(),
                getSortCriteriaPerAccount = get(),
            )
        },
        {
            ChangeSortCriteriaSideEffectFactory(
                logger = get(),
                updateSortCriteria = get(),
            )
        },
        { parameters ->
            val args = parameters.get<MessageListContract.ViewModel.Args>()
            LoadFolderInformationSideEffectFactory(
                accountIds = args.accountIds,
                folderId = args.folderId,
                logger = get(),
                folderQueryRepository = get(),
                remoteFolderQueryRepository = get(),
                profileRepository = get(),
            )
        },
        { AllConfigurationsReadySideEffectFactory(logger = get()) },
        { parameters ->
            val args = parameters.get<MessageListContract.ViewModel.Args>()
            LoadMessagesLegacySideEffect.Factory(logger = get(), legacyBridge = args.legacyMessageListBridge)
        },
        { OpenMessageSideEffect.Factory(logger = get()) },
        { ToggleMessageSideEffect.Factory(logger = get()) },
        { SetMessageActiveSideEffect.Factory(logger = get()) },
    )
}
