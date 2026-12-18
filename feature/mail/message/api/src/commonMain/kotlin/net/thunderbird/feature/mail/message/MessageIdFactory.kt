package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.BaseUuidIdentifierFactory

/**
 * Factory for creating [MessageId] values.
 */
object MessageIdFactory : BaseUuidIdentifierFactory<MessageId>(::MessageId)
