package net.zzr.thunderbird.translate

import net.zzr.thunderbird.translate.internal.HtmlTextExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlTextExtractorTest {
    @Test
    fun stripsTags() {
        val out = HtmlTextExtractor.toPlainText("<p>Hello&nbsp;<b>world</b></p>")
        assertEquals("Hello world", out.replace("\n", " ").trim())
    }
}
