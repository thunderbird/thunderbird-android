package net.thunderbird.feature.search.legacy

import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.message.LegacyThreadIdFactory
import net.thunderbird.feature.mail.message.ThreadId
import net.thunderbird.feature.mail.message.ThreadIdFactory

/**
 * Reads the value of a [net.thunderbird.feature.search.legacy.api.MessageSearchField.THREAD_ID] condition.
 *
 * A condition names its thread by the text form of its [ThreadId]. Searches saved by older versions name it by its
 * legacy number instead. A legacy number is only unique within one account, so a number is read as a thread of the
 * account with the given [accountId]. It names no thread without it, or if it is no legacy ID, such as a negative
 * number.
 *
 * @param accountId The ID of the account the search covers, or `null` if it covers none or several.
 * @return the thread, or `null` if the value names no thread.
 */
internal fun parseThreadConditionValue(value: String, accountId: AccountId?): ThreadId? {
    val legacyThreadId = value.toLongOrNull()
    if (legacyThreadId != null) {
        return if (accountId != null && LegacyThreadIdFactory.isValidLegacyId(legacyThreadId)) {
            LegacyThreadIdFactory.of(accountId.value, legacyThreadId)
        } else {
            null
        }
    }

    return runCatching { ThreadIdFactory.of(value) }.getOrNull()
}
