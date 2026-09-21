package net.thunderbird.legacy.core.mailstore.folder

import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.OutboxFolderManager

class FakeOutboxFolderManager @JvmOverloads constructor(
    private val outboxFolderId: Long = 1L,
    private val outboxIdMapping: MutableMap<AccountId, Long> = mutableMapOf(),
) : OutboxFolderManager {
    override suspend fun getOutboxFolderId(accountId: AccountId): FolderId {
        val legacyId = outboxIdMapping.getOrPut(key = accountId) { outboxFolderId }
        return LegacyFolderIdFactory.of(legacyId)
    }

    override suspend fun createOutboxFolder(accountId: AccountId): Outcome<FolderId, Exception> {
        outboxIdMapping[accountId] = outboxFolderId
        return Outcome.Success(LegacyFolderIdFactory.of(outboxFolderId))
    }

    override suspend fun hasPendingMessages(accountId: AccountId): Boolean = accountId in outboxIdMapping
}
