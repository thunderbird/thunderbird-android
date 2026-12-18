package com.fsck.k9.controller

import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId

/**
 * Stores the messages of a pending command by their legacy database ID, the format pending commands have always been
 * stored in.
 *
 * Pending commands belong to one account, so the ID of that account turns a stored legacy database ID back into a
 * [MessageId].
 */
internal class LegacyMessageIdJsonAdapter(private val accountId: AccountId) {
    @ToJson
    fun toJson(messageId: MessageId): Long {
        require(LegacyMessageIdFactory.isLegacy(messageId)) { "Message ID is not backed by legacy storage" }
        require(LegacyMessageIdFactory.belongsToAccount(messageId, accountId.value)) {
            "Message ID does not belong to this account"
        }
        return LegacyMessageIdFactory.toLegacyId(messageId)
    }

    @FromJson
    fun fromJson(legacyMessageId: Long): MessageId {
        return LegacyMessageIdFactory.of(accountId.value, legacyMessageId)
    }
}
