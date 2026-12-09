package net.thunderbird.feature.mail.message.composer.internal

import net.thunderbird.feature.mail.message.composer.dialog.SentFolderNotFoundConfirmationDialogFragmentFactory
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorViewFactory
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.html.MessageComposerHtmlSettingsProvider
import net.thunderbird.feature.mail.message.composer.internal.dialog.DefaultSentFolderNotFoundConfirmationDialogFragmentFactory
import net.thunderbird.feature.mail.message.composer.internal.html.DefaultHtmlEditorDocumentCodec
import net.thunderbird.feature.mail.message.composer.internal.html.DefaultHtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.internal.html.DefaultMessageComposerHtmlSettingsProvider
import net.thunderbird.feature.mail.message.composer.internal.html.HtmlEditorDocumentCodec
import net.thunderbird.feature.mail.message.composer.internal.signature.DefaultHtmlSignatureSanitizer
import net.thunderbird.feature.mail.message.composer.internal.ui.editor.DefaultMessageBodyEditorViewFactory
import net.thunderbird.feature.mail.message.composer.signature.HtmlSignatureSanitizer
import org.koin.dsl.module

val featureMailMessageComposerDiModule = module {
    factory<SentFolderNotFoundConfirmationDialogFragmentFactory> {
        DefaultSentFolderNotFoundConfirmationDialogFragmentFactory()
    }
    factory<MessageComposerHtmlSettingsProvider> {
        DefaultMessageComposerHtmlSettingsProvider(themeManager = get())
    }
    single<HtmlSignatureSanitizer> { DefaultHtmlSignatureSanitizer() }
    single<HtmlMessageBodySanitizer> { DefaultHtmlMessageBodySanitizer() }
    single<HtmlEditorDocumentCodec> { DefaultHtmlEditorDocumentCodec(sanitizer = get()) }
    factory<MessageBodyEditorViewFactory> {
        DefaultMessageBodyEditorViewFactory(
            themeProvider = get(),
            themeManager = get(),
            codec = get(),
            sanitizer = get(),
        )
    }
}
