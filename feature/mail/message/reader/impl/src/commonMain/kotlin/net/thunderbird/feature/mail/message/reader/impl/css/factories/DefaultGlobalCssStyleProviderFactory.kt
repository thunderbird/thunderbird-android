package net.thunderbird.feature.mail.message.reader.impl.css.factories

import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.mail.message.reader.api.css.CssClassNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.CssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.CssVariableNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.GlobalCssStyleProvider
import net.thunderbird.feature.mail.message.reader.impl.css.DefaultGlobalCssStyleProvider

internal class DefaultGlobalCssStyleProviderFactory(
    private val cssClassNameProvider: CssClassNameProvider,
    private val cssVariableNameProvider: CssVariableNameProvider,
) : GlobalCssStyleProvider.Factory {
    override fun create(htmlSettings: HtmlSettings): CssStyleProvider = DefaultGlobalCssStyleProvider(
        cssClassNameProvider = cssClassNameProvider,
        cssVariableNameProvider = cssVariableNameProvider,
    )
}
