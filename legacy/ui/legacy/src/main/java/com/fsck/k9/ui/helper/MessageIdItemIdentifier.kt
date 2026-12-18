package com.fsck.k9.ui.helper

import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.MessageId

private const val ACCOUNT_NUMBER_BIT_SHIFT = 52

/**
 * Returns the numeric ID of the message's row in a list.
 *
 * Lists with stable IDs need a numeric ID per row. This number is only used to tell rows apart. It is not the message's
 * database ID and must not be stored, passed on, or used to look up the message. Use the [MessageId] for that.
 *
 * A message backed by legacy storage gets the account number in the upper bits and its legacy database ID in the lower
 * bits, so rows of different messages never share a number. Any other message gets a number derived from both halves
 * of its ID.
 *
 * @param accountNumber The number of the account the message belongs to.
 */
fun MessageId.toItemIdentifier(accountNumber: Int): Long {
    return if (LegacyMessageIdFactory.isLegacy(this)) {
        ((accountNumber + 1).toLong() shl ACCOUNT_NUMBER_BIT_SHIFT) + LegacyMessageIdFactory.toLegacyId(this)
    } else {
        value.toLongs { mostSignificantBits, leastSignificantBits -> mostSignificantBits xor leastSignificantBits }
    }
}
