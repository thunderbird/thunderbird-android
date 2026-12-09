package net.thunderbird.legacy.core.mailstore.folder

import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.api.OutboxFolderManager

class FakeOutboxFolderManager @JvmOverloads constructor(
    private val outboxFolderId: FolderId = FolderIdFactory.create(),
    private val outboxIdMapping: MutableMap<AccountId, FolderId> = mutableMapOf(),
) : OutboxFolderManager {
    override suspend fun getOutboxFolderId(accountId: AccountId): FolderId {
        return outboxIdMapping.getOrPut(key = accountId) { outboxFolderId }
    }

    override suspend fun createOutboxFolder(accountId: AccountId): Outcome<FolderId, Exception> {
        outboxIdMapping[accountId] = outboxFolderId
        return Outcome.Success(outboxFolderId)
    }

    override suspend fun hasPendingMessages(accountId: AccountId): Boolean = accountId in outboxIdMapping
}
