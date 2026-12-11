package net.thunderbird.feature.mail.message.composer.editor

/**
 * Controls whether rich HTML formatting is available in the message body editor.
 */
enum class MessageBodyEditorMode {
    /** Rich text (WYSIWYG) and raw HTML source toggle are available. */
    RICH_HTML_AVAILABLE,

    /** Editor is locked to plain text (e.g. account MessageFormat.TEXT, OpenPGP inline, or edited plain quote). */
    PLAIN_TEXT_LOCKED,
}
