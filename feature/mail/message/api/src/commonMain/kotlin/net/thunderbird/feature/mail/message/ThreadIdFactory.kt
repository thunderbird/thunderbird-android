package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.BaseUuidIdentifierFactory

/**
 * Factory for creating [ThreadId] values.
 */
object ThreadIdFactory : BaseUuidIdentifierFactory<ThreadId>(::ThreadId)
