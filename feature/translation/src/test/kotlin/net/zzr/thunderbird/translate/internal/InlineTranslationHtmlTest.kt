package net.zzr.thunderbird.translate.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineTranslationHtmlTest {
    @Test
    fun htmlParagraphsGetTranslationDirectlyUnderEachAndImageStays() {
        val html = """
            <html><body>
            <p>Hello there.</p>
            <img src="cid:pic" alt="pic">
            <p>Second paragraph.</p>
            </body></html>
        """.trimIndent()
        val plan = InlineTranslationHtml.plan(html)
        assertEquals(listOf("Hello there.", "Second paragraph."), plan.paragraphs.map { it.text })
        val out = plan.render(listOf("你好。", "第二段。"))
        val hello = out.indexOf("Hello there.")
        val hi = out.indexOf("你好。")
        val img = out.indexOf("cid:pic")
        val second = out.indexOf("Second paragraph.")
        val secondZh = out.indexOf("第二段。")
        assertTrue(hello < hi && hi < img && img < second && second < secondZh)
        assertTrue(out.contains("tt-inline-translation"))
        assertTrue(out.contains("border-left: 3px solid #e36c09"))
    }

    @Test
    fun plainTextPreSplitsOnBlankLinesAndKeepsOrder() {
        val html = "<html><body><pre>First line\nstill first\n\nSecond paragraph\n</pre></body></html>"
        val plan = InlineTranslationHtml.plan(html)
        assertEquals(listOf("First line\nstill first", "Second paragraph"), plan.paragraphs.map { it.text })
        val out = plan.render(listOf("第一段", "第二段"))
        val first = out.indexOf("still first")
        val firstZh = out.indexOf("第一段")
        val second = out.indexOf("Second paragraph")
        val secondZh = out.indexOf("第二段")
        assertTrue("$out", first < firstZh && firstZh < second && second < secondZh)
    }

    @Test
    fun translationMarkupIsEscaped() {
        val plan = InlineTranslationHtml.plan("<html><body><p>Hi</p></body></html>")
        val out = plan.render(listOf("<script>alert(1)</script>"))
        assertFalse(out.contains("<script>alert(1)</script>"))
        assertTrue(out.contains("&lt;script&gt;"))
    }

    @Test
    fun tableCellKeepsTableAndInsertsInsideCell() {
        val html = "<html><body><table><tr><td>Cell text</td></tr></table><p>After</p></body></html>"
        val plan = InlineTranslationHtml.plan(html)
        assertEquals(plan.paragraphs.map { it.text }.toString(), listOf("Cell text", "After"), plan.paragraphs.map { it.text })
        val out = plan.render(listOf("单元格", "之后"))
        assertTrue(out.indexOf("Cell text") < out.indexOf("单元格"))
        assertTrue(out, out.indexOf("单元格") < out.indexOf("</td>"))
        assertTrue(out.contains("<table"))
    }
}
