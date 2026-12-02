package net.thunderbird.feature.mail.message.reader.impl.css

import net.thunderbird.core.common.mail.html.HtmlSettings
import net.thunderbird.feature.mail.message.reader.api.css.CssClassNameProvider
import net.thunderbird.feature.mail.message.reader.api.css.CssStyleProvider
import net.thunderbird.feature.mail.message.reader.api.css.SignatureCssStyleProvider

internal class DefaultSignatureCssStyleProviderFactory(private val cssClassNameProvider: CssClassNameProvider) : SignatureCssStyleProvider.Factory {
    override fun create(htmlSettings: HtmlSettings): CssStyleProvider =
        DefaultSignatureCssStyleProvider(cssClassNameProvider)
}
