package net.thunderbird.feature.mail.message.reader.impl

import net.thunderbird.core.common.inject.factoryListOf
import net.thunderbird.core.featureflag.FeatureFlagProvider
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey
import net.thunderbird.feature.mail.message.reader.api.css.CssVariableNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.GlobalCssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.PlainTextMessagePreElementCssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.SignatureCssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.html.MessageReaderHtmlSettingsProvider
import net.thunderbird.feature.mail.message.reader.api.ui.MessageReaderViewContract
import net.thunderbird.feature.mail.message.reader.api.ui.bridge.MessageReaderBottomSheet
import net.thunderbird.feature.mail.message.reader.impl.css.DefaultCssVariableNameProvider
import net.thunderbird.feature.mail.message.reader.impl.css.factories.DefaultGlobalCssStyleProviderFactory
import net.thunderbird.feature.mail.message.reader.impl.css.factories.DefaultPlainTextMessagePreElementCssStyleProviderFactory
import net.thunderbird.feature.mail.message.reader.impl.css.factories.DefaultSignatureCssStyleProviderFactory
import net.thunderbird.feature.mail.message.reader.impl.css.factories.LegacyGlobalCssStyleProviderFactory
import net.thunderbird.feature.mail.message.reader.impl.html.DefaultMessageReaderHtmlSettingsProvider
import net.thunderbird.feature.mail.message.reader.impl.ui.MailPart
import net.thunderbird.feature.mail.message.reader.impl.ui.MessageReaderViewModel
import net.thunderbird.feature.mail.message.reader.impl.ui.molecule.DefaultMessageReaderBottomSheet
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val featureMailMessageReaderDiModule = module {
    factory<MessageReaderHtmlSettingsProvider> { DefaultMessageReaderHtmlSettingsProvider(get(), get()) }
    single<CssVariableNameProvider> { DefaultCssVariableNameProvider(get()) }
    factory<GlobalCssStyleProvider.Factory> {
        val featureFlagProvider = get<FeatureFlagProvider>()
        if (featureFlagProvider.provide(GeneratedFeatureFlagKey.USE_NEW_MESSAGE_READER_CSS_STYLES).isEnabled()) {
            DefaultGlobalCssStyleProviderFactory(
                cssClassNameProvider = get(),
                cssVariableNameProvider = get(),
            )
        } else {
            // TODO(#10498): Remove when UseNewMessageReaderCssStyles is no longer required
            LegacyGlobalCssStyleProviderFactory()
        }
    }
    factory<SignatureCssStyleProvider.Factory> {
        DefaultSignatureCssStyleProviderFactory(
            get(),
        )
    }
    factory<PlainTextMessagePreElementCssStyleProvider.Factory> {
        DefaultPlainTextMessagePreElementCssStyleProviderFactory(
            cssClassNameProvider = get(),
        )
    }
    factoryListOf(
        { get<GlobalCssStyleProvider.Factory>() },
        { get<SignatureCssStyleProvider.Factory>() },
        { get<PlainTextMessagePreElementCssStyleProvider.Factory>() },
    )

    single<MessageReaderBottomSheet> { DefaultMessageReaderBottomSheet }

    viewModel<MessageReaderViewContract.ViewModel<MailPart>> {
        MessageReaderViewModel(attachmentViewInfoMapper = get())
    }
}
