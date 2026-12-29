package net.thunderbird.feature.mail.message.domain

import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.MessageAddress
import net.thunderbird.piisafe.annotation.PiiSafe

/**
 * Keeps track of the recipients messages were sent to.
 */
interface ContactedRecipientRepository {
    /**
     * Remember that a message was sent to the [recipients] from the given account.
     */
    suspend fun create(
        accountId: AccountId,
        recipients: List<MessageAddress>,
    ): Outcome<Unit, ContactedRecipientError>

    /**
     * Find recipients in all accounts. The most recently contacted ones of each account come first.
     */
    suspend fun findAllByCriteria(
        criteria: ContactedRecipientCriteria,
    ): Outcome<List<MessageAddress>, ContactedRecipientError>

    /**
     * Forget the [recipient] in all accounts.
     */
    suspend fun delete(recipient: MessageAddress): Outcome<Unit, ContactedRecipientError>
}

sealed interface ContactedRecipientError {
    data object StorageUnavailable : ContactedRecipientError
}

/**
 * @property query Text to look for in the email address and the display name.
 */
@PiiSafe.HasPii
data class ContactedRecipientCriteria(
    @get:PiiSafe.Mask
    val query: String,
)
