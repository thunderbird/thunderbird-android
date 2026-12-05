package net.thunderbird.feature.mail.message.reader.impl.css.factories

import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.mail.message.reader.api.css.CssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.GlobalCssStyleProvider
import net.thunderbird.feature.mail.message.reader.impl.css.LegacyGlobalCssStyleProvider

internal class LegacyGlobalCssStyleProviderFactory : GlobalCssStyleProvider.Factory {
    override fun create(htmlSettings: HtmlSettings): CssStyleProvider = LegacyGlobalCssStyleProvider(
        useDarkMode = htmlSettings.useDarkMode,
    )
}
