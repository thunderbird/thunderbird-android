package com.fsck.k9.controller

import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId

/**
 * Stores the messages of a pending command by their legacy database ID, the format pending commands have always been
 * stored in.
 */
internal class LegacyMessageIdJsonAdapter {
    @ToJson
    fun toJson(messageId: MessageId): Long {
        require(LegacyMessageIdFactory.isLegacy(messageId)) { "Message ID is not backed by legacy storage" }
        return LegacyMessageIdFactory.toLegacyId(messageId)
    }

    @FromJson
    fun fromJson(legacyMessageId: Long): MessageId {
        return LegacyMessageIdFactory.of(legacyMessageId)
    }
}
