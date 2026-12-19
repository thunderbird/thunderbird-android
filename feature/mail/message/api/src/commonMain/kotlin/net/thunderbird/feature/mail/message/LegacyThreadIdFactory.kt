package net.thunderbird.feature.mail.message

import net.thunderbird.core.architecture.model.LegacyEntityIdFactory

/**
 * Factory for creating [ThreadId] values.
 *
 * A legacy thread ID is derived from the legacy number of the thread's root. The legacy database changes that root
 * when two threads merge, so the ID of a thread can change too.
 */
object LegacyThreadIdFactory : LegacyEntityIdFactory<ThreadId>(
    entityByteRepresentation = ByteRepresentation.THREADS,
    fromUuid = ::ThreadId,
)
