package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.LegacyEntityIdFactory

/**
 * Factory for creating [MessageId] values.
 */
object LegacyMessageIdFactory : LegacyEntityIdFactory<MessageId>(
    entityByteRepresentation = ByteRepresentation.MESSAGE,
    fromUuid = ::MessageId,
)
