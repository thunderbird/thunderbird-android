package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.BaseUuidIdentifierFactory

/**
 * Factory for creating [AttachmentId] values.
 */
object AttachmentIdFactory : BaseUuidIdentifierFactory<AttachmentId>(::AttachmentId)
