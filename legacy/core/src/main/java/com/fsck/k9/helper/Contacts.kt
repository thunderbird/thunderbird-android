package com.fsck.k9.helper

import com.fsck.k9.mail.Address
import kotlinx.coroutines.runBlocking
import net.thunderbird.components.core.outcome.fold
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.MessageAddress
import net.thunderbird.feature.mail.message.domain.ContactedRecipientCriteria
import net.thunderbird.feature.mail.message.domain.ContactedRecipientRepository

/**
 * Helper class to use [ContactedRecipientRepository] from Java. Don't call this from the main thread.
 */
class Contacts(private val contactedRecipientRepository: ContactedRecipientRepository) {
    /**
     * Mark the provided email addresses as contacted.
     */
    fun markAsContacted(accountId: AccountId, addresses: Array<Address>) {
        runBlocking { contactedRecipientRepository.create(accountId, addresses.map { it.toMessageAddress() }) }
    }

    /**
     * Forget the provided email address in all accounts.
     */
    fun removeContacted(address: Address) {
        runBlocking { contactedRecipientRepository.delete(address.toMessageAddress()) }
    }

    /**
     * Find contacted email addresses in all accounts.
     */
    fun findContacted(query: String): List<Address> {
        return runBlocking { contactedRecipientRepository.findAllByCriteria(ContactedRecipientCriteria(query)) }
            .fold(onSuccess = { it }, onFailure = { emptyList() })
            .map { Address(it.value, it.label.takeIf { label -> label != it.value }, false) }
    }

    private fun Address.toMessageAddress(): MessageAddress {
        return MessageAddress(value = address, label = personal.orEmpty().ifBlank { address })
    }
}
