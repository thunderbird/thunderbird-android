package net.thunderbird.feature.mail.folder.api

import androidx.annotation.Discouraged
import kotlinx.coroutines.runBlocking
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Manages outbox folders for accounts.
 *
 * An outbox folder is a special folder used to store messages that are waiting to be sent.
 * This interface provides methods for getting and creating outbox folders.
 */
public interface OutboxFolderManager {
    /**
     * Gets the folder ID of the outbox folder for the given account.
     *
     * The outbox folder is created if the account doesn't have one.
     *
     * @param accountId The ID of the account.
     * @return The folder ID of the outbox folder.
     * @throws Exception If the outbox folder is missing and could not be created.
     */
    public suspend fun getOutboxFolderId(accountId: AccountId): FolderId

    /**
     * Gets the outbox folder ID for the given account.
     *
     * The outbox folder is created if the account doesn't have one.
     *
     * This is a blocking call and should not be used on the main thread.
     *
     * @param accountId The account ID.
     * @return The outbox folder ID.
     * @throws Exception If the outbox folder is missing and could not be created.
     */
    @Discouraged(message = "Avoid blocking calls from the main thread. Use getOutboxFolderId instead.")
    public fun getOutboxFolderIdSync(accountId: AccountId): FolderId = runBlocking {
        getOutboxFolderId(accountId)
    }

    /**
     * Creates an outbox folder for the given account.
     *
     * @param accountId The ID of the account for which to create the outbox folder.
     * @return An [Outcome] that resolves to the ID of the created outbox folder on success,
     * or an [Exception] on failure.
     */
    public suspend fun createOutboxFolder(accountId: AccountId): Outcome<FolderId, Exception>

    /**
     * Checks if there are any pending messages in the outbox for the given account.
     *
     * @param accountId The ID of the account.
     * @return `true` if there are pending messages, `false` otherwise.
     */
    public suspend fun hasPendingMessages(accountId: AccountId): Boolean
}
