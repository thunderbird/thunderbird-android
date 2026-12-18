package net.thunderbird.app.common.feature.mail.message.data.repository

import app.k9mail.legacy.mailstore.MessageStoreManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.outcome.Outcome
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.domain.GetMessageIdCriteria
import net.thunderbird.feature.mail.message.domain.MessageQueryError
import net.thunderbird.feature.mail.message.domain.MessageQueryRepository

private const val TAG = "DefaultMessageQueryRepository"
private const val LOG_ID = "[repository][message-query]"

class DefaultMessageQueryRepository(
    private val logger: Logger,
    private val messageStoreManager: MessageStoreManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MessageQueryRepository {
    override suspend fun findIdByCriteria(
        accountId: AccountId,
        criteria: GetMessageIdCriteria,
    ): Outcome<MessageId?, MessageQueryError> = withContext(ioDispatcher) {
        logger.verbose(TAG) { "$LOG_ID finding message id by account id = '$accountId' and criteria = $criteria" }
        val messageStore = messageStoreManager.getMessageStore(accountId)
        val legacyMessageId = messageStore.getMessageId(
            folderId = criteria.folderId,
            messageServerId = criteria.messageServerId.value,
        )
        val messageId = legacyMessageId?.let(LegacyMessageIdFactory::of)
        logger.verbose(TAG) { "message id = '$messageId'" }
        Outcome.success(messageId)
    }
}
