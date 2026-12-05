package com.fsck.k9.mailstore

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.api.SpecialFolderUpdater
import net.thunderbird.feature.mail.folder.api.data.repository.FolderDetailsRepository
import net.thunderbird.feature.mail.folder.api.data.repository.RemoteFolderQueryRepository

class DefaultSpecialFolderUpdaterFactory(
    private val accountManager: LegacyAccountManager,
    private val remoteFolderQueryRepository: RemoteFolderQueryRepository,
    private val folderDetailsRepository: FolderDetailsRepository,
    private val specialFolderSelectionStrategy: SpecialFolderSelectionStrategy,
    private val coroutineScope: CoroutineScope,
    private val logger: Logger,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SpecialFolderUpdater.Factory {
    override fun create(accountId: AccountId): SpecialFolderUpdater = DefaultSpecialFolderUpdater(
        accountManager = accountManager,
        remoteFolderQueryRepository = remoteFolderQueryRepository,
        folderDetailsRepository = folderDetailsRepository,
        specialFolderSelectionStrategy = specialFolderSelectionStrategy,
        accountId = accountId,
        coroutineScope = coroutineScope,
        logger = logger,
        ioDispatcher = ioDispatcher,
    )
}
