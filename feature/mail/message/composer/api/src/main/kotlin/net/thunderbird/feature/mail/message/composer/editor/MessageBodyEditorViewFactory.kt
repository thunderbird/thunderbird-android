package net.thunderbird.feature.mail.message.composer.editor

import android.content.Context

/**
 * Factory creating a [MessageBodyEditorController] backed by Jetpack Compose for embedding in View-based screens.
 */
fun interface MessageBodyEditorViewFactory {
    fun create(
        context: Context,
        listener: MessageBodyEditorListener,
    ): MessageBodyEditorController
}
