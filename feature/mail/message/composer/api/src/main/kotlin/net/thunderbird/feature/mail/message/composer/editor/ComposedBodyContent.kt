package net.thunderbird.feature.mail.message.composer.editor

/**
 * Snapshot of the message composer body content in both plain-text and optional HTML fragment form.
 *
 * @property plainText Plain-text representation of the body (LF line endings).
 * @property htmlFragment Sanitized HTML fragment when HTML editing/formatting is active, or null for plain-text mode.
 * @property hasRichFormatting True when the body contains rich formatting or raw HTML markup beyond plain text.
 * @property cursorPosition Current selection start / caret offset in the active editor field.
 */
data class ComposedBodyContent(
    val plainText: String,
    val htmlFragment: String?,
    val hasRichFormatting: Boolean,
    val cursorPosition: Int,
)
