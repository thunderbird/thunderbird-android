package net.thunderbird.feature.mail.message.composer.editor

/**
 * Listener notified when the message body editor's content, rich-formatting presence, or focus changes.
 */
interface MessageBodyEditorListener {
    fun onContentChanged(hasRichFormatting: Boolean)

    fun onEditorFocusChanged(hasFocus: Boolean)
}
