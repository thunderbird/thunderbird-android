package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import android.content.Context
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.core.ui.theme.api.ThemeManager
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorController
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorListener
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorViewFactory
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlEditorDocumentCodec

internal class DefaultMessageBodyEditorViewFactory(
    private val themeProvider: FeatureThemeProvider,
    private val themeManager: ThemeManager,
    private val codec: HtmlEditorDocumentCodec,
    private val sanitizer: HtmlMessageBodySanitizer,
) : MessageBodyEditorViewFactory {
    override fun create(
        context: Context,
        listener: MessageBodyEditorListener,
    ): MessageBodyEditorController = ComposeMessageBodyEditorController(
        context = context,
        listener = listener,
        viewModel = HtmlMessageEditorViewModel(codec = codec, sanitizer = sanitizer),
        themeProvider = themeProvider,
        themeManager = themeManager,
    )
}
