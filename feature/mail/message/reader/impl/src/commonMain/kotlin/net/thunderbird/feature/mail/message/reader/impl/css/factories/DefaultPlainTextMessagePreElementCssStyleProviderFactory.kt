package net.thunderbird.feature.mail.message.reader.impl.css.factories

import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.mail.message.reader.api.css.CssClassNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.PlainTextMessagePreElementCssStyleProvider
import net.thunderbird.feature.mail.message.reader.impl.css.DefaultPlainTextMessagePreElementCssStyleProvider

internal class DefaultPlainTextMessagePreElementCssStyleProviderFactory(
    private val cssClassNameProvider: CssClassNameProvider,
) : PlainTextMessagePreElementCssStyleProvider.Factory {
    override fun create(htmlSettings: HtmlSettings): PlainTextMessagePreElementCssStyleProvider {
        return DefaultPlainTextMessagePreElementCssStyleProvider(
            cssClassNameProvider = cssClassNameProvider,
            useFixedWidthFont = htmlSettings.useFixedWidthFont,
        )
    }
}
