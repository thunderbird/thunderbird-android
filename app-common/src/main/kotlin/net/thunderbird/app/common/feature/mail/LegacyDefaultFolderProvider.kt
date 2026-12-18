package net.thunderbird.app.common.feature.mail

import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.api.DefaultFolderProvider
import net.thunderbird.feature.mail.folder.api.OutboxFolderManager

internal class LegacyDefaultFolderProvider(
    private val outboxFolderManager: OutboxFolderManager,
    private val accountManager: LegacyAccountManager,
) : DefaultFolderProvider {
    override fun getDefaultFolder(accountId: AccountId): FolderId {
        val account = accountManager.findById(accountId) ?: error("Account not found")
        // Until the UI can handle the case where no remote folders have been fetched yet, we fall back to the Outbox
        // which should always exist.
        return account.autoExpandFolderId
            ?: account.inboxFolderId
            ?: outboxFolderManager.getOutboxFolderIdSync(accountId)
    }
}
