package net.thunderbird.app.common.feature.mail.message.data.repository

import app.k9mail.legacy.mailstore.MessageStoreManager
import com.fsck.k9.mail.Address
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.MessageAddress
import net.thunderbird.feature.mail.message.domain.ContactedRecipientCriteria
import net.thunderbird.feature.mail.message.domain.ContactedRecipientError
import net.thunderbird.feature.mail.message.domain.ContactedRecipientRepository

private const val TAG = "DefaultContactedRecipientRepository"
private const val CONTACTED_RECIPIENTS = "contactedRecipients"
private const val MAX_CONTACTED_RECIPIENTS = 1000

class DefaultContactedRecipientRepository(
    private val logger: Logger,
    private val messageStoreManager: MessageStoreManager,
    private val accountManager: LegacyAccountManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ContactedRecipientRepository {
    private val mutex = Mutex()

    override suspend fun create(
        accountId: AccountId,
        recipients: List<MessageAddress>,
    ): Outcome<Unit, ContactedRecipientError> = accessStorage {
        // Names can come from received messages. Don't remember names that pretend to be an email address.
        val contacted = recipients.map { if ('@' in it.label) it.copy(label = it.value) else it }

        if (contacted.isNotEmpty()) {
            update(accountId) { contacted + it }
        }
    }

    override suspend fun findAllByCriteria(
        criteria: ContactedRecipientCriteria,
    ): Outcome<List<MessageAddress>, ContactedRecipientError> = accessStorage {
        accountManager.findAll()
            .flatMap { read(it.id).withIndex() }
            .sortedBy { it.index }
            .map { it.value }
            .mergeDuplicates()
            .filter {
                it.value.contains(criteria.query, ignoreCase = true) ||
                    it.label.contains(criteria.query, ignoreCase = true)
            }
    }

    override suspend fun delete(recipient: MessageAddress): Outcome<Unit, ContactedRecipientError> = accessStorage {
        for (account in accountManager.findAll()) {
            update(account.id) { contacted ->
                contacted.filterNot { it.value.equals(recipient.value, ignoreCase = true) }
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun <T> accessStorage(block: () -> T): Outcome<T, ContactedRecipientError> =
        withContext(ioDispatcher) {
            mutex.withLock {
                try {
                    Outcome.success(block())
                } catch (e: Exception) {
                    logger.error(TAG, e) { "Couldn't access contacted recipients" }
                    Outcome.failure(ContactedRecipientError.StorageUnavailable)
                }
            }
        }

    private fun read(accountId: AccountId): List<MessageAddress> {
        return Address.unpack(messageStoreManager.getMessageStore(accountId).getExtraString(CONTACTED_RECIPIENTS))
            .map { MessageAddress(value = it.address, label = it.personal ?: it.address) }
    }

    private fun update(accountId: AccountId, transform: (List<MessageAddress>) -> List<MessageAddress>) {
        val contacted = transform(read(accountId)).mergeDuplicates().take(MAX_CONTACTED_RECIPIENTS)
            .map { Address(it.value, it.label.takeIf { label -> label != it.value }, false) }

        messageStoreManager.getMessageStore(accountId)
            .setExtraString(CONTACTED_RECIPIENTS, Address.pack(contacted.toTypedArray()))
    }

    private fun List<MessageAddress>.mergeDuplicates(): List<MessageAddress> {
        return groupBy { it.value.lowercase() }.values
            .map { duplicates -> duplicates.firstOrNull { it.label != it.value } ?: duplicates.first() }
    }
}
