package net.thunderbird.feature.mail.folder.api

import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Decides which folder to display when an account is selected.
 */
public interface DefaultFolderProvider {
    /**
     * Returns the folder to display when the account is selected.
     *
     * @throws IllegalStateException if the account doesn't exist.
     */
    public fun getDefaultFolder(accountId: AccountId): FolderId
}
