package com.fsck.k9.mail.internet

import net.thunderbird.components.core.logging.Logger

/**
 * A problem found while decoding MIME data, usually caused by malformed input in a received message.
 *
 * Decoding continues with a fallback. The issue is reported to a [MimeDecodingIssueReporter] so the caller can decide
 * whether to log it.
 */
sealed interface MimeDecodingIssue {
    /**
     * An encoded word (RFC 2047) without encoded text, e.g. `=?utf-8?Q??=`.
     *
     * The encoded word isn't included, because it is header content (e.g. a subject or display name).
     */
    data object MissingEncodedText : MimeDecodingIssue

    /**
     * An encoded word (RFC 2047) with an encoding other than `Q` or `B`.
     *
     * The encoded word isn't included, because it is header content (e.g. a subject or display name).
     */
    data object UnknownEncoding : MimeDecodingIssue

    /**
     * A charset that isn't supported, so decoding falls back to [fallbackCharset].
     */
    data class UnsupportedCharset(val charset: String, val fallbackCharset: String) : MimeDecodingIssue
}

/**
 * Receives [MimeDecodingIssue]s found while decoding MIME data.
 */
fun interface MimeDecodingIssueReporter {
    fun report(issue: MimeDecodingIssue)

    companion object {
        /**
         * A reporter that ignores all issues.
         */
        @JvmField
        val NONE = MimeDecodingIssueReporter { }

        /**
         * A reporter that logs each issue to [logger].
         */
        @JvmStatic
        fun logging(logger: Logger) = MimeDecodingIssueReporter { issue -> issue.logTo(logger) }
    }
}

private const val DECODER_TAG = "DecoderUtil"
private const val CHARSET_TAG = "CharsetSupport"

/**
 * Logs this issue to [logger] at the level used before issues were reported instead of logged.
 */
fun MimeDecodingIssue.logTo(logger: Logger) {
    when (this) {
        MimeDecodingIssue.MissingEncodedText -> logger.warn(tag = DECODER_TAG) {
            "Missing encoded text in encoded word"
        }

        MimeDecodingIssue.UnknownEncoding -> logger.warn(tag = DECODER_TAG) {
            "Unknown encoding in encoded word"
        }

        is MimeDecodingIssue.UnsupportedCharset -> logger.error(tag = CHARSET_TAG) {
            "I don't know how to deal with the charset $charset. Falling back to $fallbackCharset"
        }
    }
}
