package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer

internal class FakeHtmlMessageBodySanitizer : HtmlMessageBodySanitizer {
    override fun sanitize(html: String): String = html.replace(Regex("<script>.*?</script>"), "")
}
