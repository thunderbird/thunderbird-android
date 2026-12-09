package net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.factory

import kotlinx.coroutines.CoroutineScope
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.profile.AccountProfileRepository
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.api.data.repository.FolderQueryRepository
import net.thunderbird.feature.mail.folder.api.data.repository.RemoteFolderQueryRepository
import net.thunderbird.feature.mail.message.list.internal.ui.state.sideeffect.LoadFolderInformationSideEffect
import net.thunderbird.feature.mail.message.list.ui.effect.MessageListEffect
import net.thunderbird.feature.mail.message.list.ui.event.MessageListEvent
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandler
import net.thunderbird.feature.mail.message.list.ui.state.sideeffect.MessageListStateSideEffectHandlerFactory

internal class LoadFolderInformationSideEffectFactory(
    private val accountIds: Set<AccountId>,
    private val folderId: FolderId?,
    private val logger: Logger,
    private val folderQueryRepository: FolderQueryRepository,
    private val remoteFolderQueryRepository: RemoteFolderQueryRepository,
    private val profileRepository: AccountProfileRepository,
) : MessageListStateSideEffectHandlerFactory {
    override fun create(
        scope: CoroutineScope,
        dispatch: suspend (MessageListEvent) -> Unit,
        dispatchUiEffect: suspend (MessageListEffect) -> Unit,
    ): MessageListStateSideEffectHandler = LoadFolderInformationSideEffect(
        accountIds = accountIds,
        folderId = folderId,
        dispatch = dispatch,
        logger = logger,
        folderQueryRepository = folderQueryRepository,
        remoteFolderQueryRepository = remoteFolderQueryRepository,
        profileRepository = profileRepository,
    )
}
