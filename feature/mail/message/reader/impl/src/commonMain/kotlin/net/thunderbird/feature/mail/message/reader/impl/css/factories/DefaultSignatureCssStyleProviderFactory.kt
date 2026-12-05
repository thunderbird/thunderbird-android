package net.thunderbird.feature.mail.message.reader.impl.css.factories

import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.mail.message.reader.api.css.CssClassNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.CssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.SignatureCssStyleProvider
import net.thunderbird.feature.mail.message.reader.impl.css.DefaultSignatureCssStyleProvider

internal class DefaultSignatureCssStyleProviderFactory(
    private val cssClassNameProvider: CssClassNameProvider,
) : SignatureCssStyleProvider.Factory {
    override fun create(htmlSettings: HtmlSettings): CssStyleProvider =
        DefaultSignatureCssStyleProvider(cssClassNameProvider)
}
