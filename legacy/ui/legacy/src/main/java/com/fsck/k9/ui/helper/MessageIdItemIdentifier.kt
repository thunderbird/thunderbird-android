package com.fsck.k9.ui.helper

import net.thunderbird.feature.mail.message.MessageId

/**
 * Returns a number derived from both halves of this message ID, used to build the numeric ID of the message's row in
 * a list.
 *
 * Lists with stable IDs need a numeric ID per row. This number is only used to tell rows apart; it is not the
 * message's database ID and must not be stored or passed on.
 */
fun MessageId.toItemIdentifier(): Long {
    return value.toLongs { mostSignificantBits, leastSignificantBits -> mostSignificantBits xor leastSignificantBits }
}
