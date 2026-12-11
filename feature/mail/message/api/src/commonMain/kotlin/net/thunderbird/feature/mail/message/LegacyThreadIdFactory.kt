package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.LegacyEntityIdFactory

/**
 * Factory for creating [ThreadId] values.
 */
object LegacyThreadIdFactory : LegacyEntityIdFactory<ThreadId>(
    entityByteRepresentation = ByteRepresentation.THREADS,
    fromUuid = ::ThreadId,
)
