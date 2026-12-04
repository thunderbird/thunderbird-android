package com.fsck.k9.view

import com.fsck.k9.mail.Address
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.outcome.fold
import net.thunderbird.core.common.net.HostNameUtils
import org.apache.james.mime4j.util.CharsetUtil

private const val TAG = "UserInputEmailAddressParser"

/**
 * Used to parse name & email address pairs entered by the user.
 *
 * TODO: Build a custom implementation that can deal with typical inputs from users who are not familiar with the
 *  RFC 5322 address-list syntax. See (ignored) tests in `UserInputEmailAddressParserTest`.
 */
internal class UserInputEmailAddressParser(private val logger: Logger) {

    @Throws(NonAsciiEmailAddressException::class)
    fun parse(input: String): List<Address> {
        return Address.parseUnencoded(input)
            .mapNotNull { address ->
                when {
                    address.isIncomplete() -> null
                    address.isNonAsciiAddress() -> throw NonAsciiEmailAddressException(address.address)
                    address.isInvalidDomainPart() -> null
                    else -> Address.tryParse(address.toEncodedString()).fold(
                        onSuccess = { it },
                        onFailure = { error ->
                            logger.error(tag = TAG, throwable = error) { "Failed to parse address list" }
                            emptyArray()
                        },
                    ).firstOrNull()
                }
            }
    }

    private fun Address.isIncomplete() = hostname.isNullOrBlank()

    private fun Address.isNonAsciiAddress() = !CharsetUtil.isASCII(address)

    private fun Address.isInvalidDomainPart() = HostNameUtils.isLegalHostNameOrIP(hostname) == null
}

internal class NonAsciiEmailAddressException(message: String) : Exception(message)
