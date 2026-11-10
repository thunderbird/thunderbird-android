package com.fsck.k9.mail.store.imap

import com.fsck.k9.mail.filter.FixedLengthInputStream
import java.io.IOException
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.common.exception.MessagingException

const val LITERAL_HANDLED = 1

internal class FetchBodyCallback(
    private val messageMap: Map<String, ImapMessage>,
    private val logger: Logger,
) : ImapResponseCallback {
    @Throws(MessagingException::class, IOException::class)
    override fun foundLiteral(
        response: ImapResponse,
        literal: FixedLengthInputStream,
    ): Any? {
        if (response.tag == null &&
            ImapResponseParser.equalsIgnoreCase(response[1], "FETCH")
        ) {
            val fetchList = response.getKeyedValue("FETCH") as ImapList
            val uid = fetchList.getKeyedString("UID")

            val message = messageMap[uid]
            message?.parse(literal, logger)

            // Return placeholder object
            return LITERAL_HANDLED
        }
        return null
    }
}
