package net.thunderbird.feature.mail.folder.api

import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Decides which folder to display when an account is selected.
 */
public interface DefaultFolderProvider {
    public fun getDefaultFolder(accountId: AccountId): FolderId
}
