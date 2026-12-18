package net.zzr.thunderbird.translate.internal

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

/**
 * Inserts each translated paragraph into the displayed message HTML, directly under
 * the original paragraph it belongs to. The stored message is never modified.
 *
 * Paragraphs are the leaf text blocks of the rendered HTML (p, headings, list items,
 * table cells, divs that only hold inline content). Plain-text mail is a <pre>, so its
 * paragraphs are the runs of lines separated by blank lines.
 */
object InlineTranslationHtml {
    private const val MARK = "data-tt-inline"

    private val BLOCK_TAGS = setOf(
        "address", "article", "aside", "blockquote", "center", "dd", "div", "dl", "dt",
        "fieldset", "figcaption", "figure", "footer", "form", "h1", "h2", "h3", "h4", "h5",
        "h6", "header", "hr", "li", "main", "nav", "ol", "p", "pre", "section", "table",
        "tbody", "td", "tfoot", "th", "thead", "tr", "ul",
    )

    private val SKIP_TAGS = setOf("script", "style", "noscript", "template", "head")

    class Paragraph internal constructor(
        val text: String,
        private val anchor: Node,
        private val inside: Boolean,
    ) {
        internal fun insert(node: Node) {
            if (inside && anchor is Element) {
                anchor.appendChild(node)
            } else {
                anchor.after(node)
            }
        }
    }

    class Plan internal constructor(
        private val documentHtml: () -> String,
        val paragraphs: List<Paragraph>,
        private val document: org.jsoup.nodes.Document,
    ) {
        /** Source text sent for translation: one paragraph per block, separated by a blank line. */
        fun sourceText(): String = paragraphs.joinToString("\n\n") { it.text }

        /**
         * Returns HTML with [translations] inserted under the matching paragraphs.
         * [translations] must have the same size as [paragraphs].
         */
        fun render(translations: List<String>): String {
            require(translations.size == paragraphs.size) {
                "translation count ${translations.size} != paragraph count ${paragraphs.size}"
            }
            document.select("[$MARK]").remove()
            ensureStyle(document)
            paragraphs.forEachIndexed { index, paragraph ->
                val translated = translations[index].trim()
                if (translated.isEmpty()) return@forEachIndexed
                val block = document.createElement("span")
                block.attr(MARK, "1")
                block.addClass("tt-inline-translation")
                block.attr("dir", "auto")
                // text() escapes, so a translation can never inject markup.
                block.text(translated)
                paragraph.insert(block)
            }
            return documentHtml()
        }
    }

    fun plan(html: String): Plan {
        val document = Jsoup.parse(html, Parser.htmlParser().setTrackErrors(0))
        document.outputSettings()
            .prettyPrint(false)
            .outline(false)
        val paragraphs = ArrayList<Paragraph>()
        val body = document.body()
        collect(body, paragraphs)
        return Plan(
            documentHtml = { document.outerHtml() },
            paragraphs = paragraphs,
            document = document,
        )
    }

    /** Splits a whole-body translation back into paragraphs. */
    fun splitTranslated(translated: String): List<String> {
        val normalized = translated.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun collect(parent: Element, out: MutableList<Paragraph>) {
        if (parent.normalName() in SKIP_TAGS) return
        if (parent.normalName() == "pre") {
            collectPre(parent, out)
            return
        }
        val children = parent.childNodes()
        var run = ArrayList<Node>()
        fun flushRun() {
            if (run.isEmpty()) return
            val text = plainOf(run)
            if (text.isNotBlank()) {
                out += Paragraph(text, run.last(), inside = false)
            }
            run = ArrayList()
        }
        for (child in children) {
            if (child is Element && child.normalName() in SKIP_TAGS) continue
            if (child is Element && isBlock(child)) {
                flushRun()
                if (isLeafBlock(child) && visibleText(child).isNotBlank()) {
                    out += Paragraph(visibleText(child), child, inside = child.normalName() == "td" || child.normalName() == "th")
                } else {
                    collect(child, out)
                }
            } else {
                run += child
            }
        }
        flushRun()
    }

    private fun collectPre(pre: Element, out: MutableList<Paragraph>) {
        val children = pre.childNodes()
        var run = ArrayList<Node>()
        fun flushRun() {
            if (run.isEmpty()) return
            splitRunByBlankLines(run, out)
            run = ArrayList()
        }
        for (child in children) {
            if (child is Element && child.normalName() in SKIP_TAGS) continue
            if (child is Element && isBlock(child) && child.normalName() != "pre") {
                flushRun()
                if (child.normalName() == "blockquote" || !isLeafBlock(child)) {
                    collect(child, out)
                } else if (visibleText(child).isNotBlank()) {
                    out += Paragraph(visibleText(child), child, inside = child.normalName() == "td" || child.normalName() == "th")
                }
            } else if (child is Element && child.normalName() == "pre") {
                flushRun()
                collectPre(child, out)
            } else {
                run += child
            }
        }
        flushRun()
    }

    /**
     * A run of text/inline nodes inside <pre>. Blank lines separate paragraphs.
     * Text nodes are split at those blank lines so each translation can sit
     * directly after its own paragraph instead of after the whole <pre>.
     */
    private fun splitRunByBlankLines(run: List<Node>, out: MutableList<Paragraph>) {
        val expanded = ArrayList<Node>()
        for (node in run) {
            if (node is TextNode) {
                expanded += splitTextNodeOnBlankLines(node)
            } else {
                expanded += node
            }
        }
        var currentNodes = ArrayList<Node>()
        var currentText = StringBuilder()
        fun flush() {
            val text = normalize(currentText.toString())
            val anchor = currentNodes.lastOrNull()
            if (text.isNotBlank() && anchor != null) {
                out += Paragraph(text, anchor, inside = false)
            }
            currentNodes = ArrayList()
            currentText = StringBuilder()
        }
        for (node in expanded) {
            if (node is TextNode && node.wholeText.isBlank() && node.wholeText.contains('\n')) {
                // Separator left between paragraphs. Keep it in the document, end the paragraph before it.
                flush()
                continue
            }
            currentNodes += node
            currentText.append(plainOf(listOf(node)))
            if (node is TextNode && endsParagraph(node.wholeText)) {
                flush()
            }
        }
        flush()
    }

    private fun endsParagraph(text: String): Boolean =
        Regex("\n[ \t]*\n[ \t]*$").containsMatchIn(text)

    /** Splits one text node so each blank-line separator becomes its own node. */
    private fun splitTextNodeOnBlankLines(node: TextNode): List<Node> {
        val result = ArrayList<Node>()
        var current = node
        val pattern = Regex("\n[ \t]*\n+")
        while (true) {
            val match = pattern.find(current.wholeText) ?: break
            val beforeEnd = match.range.first
            val afterStart = match.range.last + 1
            if (beforeEnd > 0) {
                val rest = current.splitText(beforeEnd)
                result += current
                current = rest
                val sepLen = afterStart - beforeEnd
                if (sepLen < current.wholeText.length) {
                    val after = current.splitText(sepLen)
                    result += current
                    current = after
                } else {
                    result += current
                    return result
                }
            } else {
                val sepLen = afterStart
                if (sepLen < current.wholeText.length) {
                    val after = current.splitText(sepLen)
                    result += current
                    current = after
                } else {
                    result += current
                    return result
                }
            }
        }
        result += current
        return result
    }

    private fun isBlock(element: Element): Boolean = element.normalName() in BLOCK_TAGS

    private fun isLeafBlock(element: Element): Boolean {
        if (element.normalName() == "pre") return false
        return element.children().none { child ->
            isBlock(child) || child.children().any { isBlock(it) } || hasBlockDescendant(child)
        }
    }

    private fun hasBlockDescendant(element: Element): Boolean {
        if (isBlock(element)) return true
        return element.children().any { hasBlockDescendant(it) }
    }

    private fun visibleText(element: Element): String = normalize(element.wholeText())

    private fun plainOf(nodes: List<Node>): String {
        val sb = StringBuilder()
        for (node in nodes) {
            when (node) {
                is TextNode -> sb.append(node.wholeText)
                is Element -> {
                    if (node.normalName() == "br") sb.append('\n')
                    else sb.append(node.wholeText())
                }
            }
        }
        return normalize(sb.toString())
    }

    private fun normalize(text: String): String =
        text.replace('\u00a0', ' ').replace(Regex("[ \\t\\x0B\\f\\r]+"), " ").trim()

    private fun ensureStyle(document: org.jsoup.nodes.Document) {
        if (document.select("style[$MARK]").isNotEmpty()) return
        val style = document.createElement("style")
        style.attr(MARK, "style")
        style.appendText(
            """
            .tt-inline-translation {
              color: #c2410c !important;
              border-left: 3px solid #e36c09 !important;
              padding: 1px 0 1px 10px !important;
              margin: 2px 0 10px 0 !important;
              display: block !important;
              white-space: pre-wrap !important;
              background: transparent !important;
              font-weight: 400 !important;
            }
            @media (prefers-color-scheme: dark) {
              .tt-inline-translation {
                color: #ffb060 !important;
                border-left-color: #ff9a3c !important;
              }
            }
            """.trimIndent(),
        )
        val head = document.head()
        head.appendChild(style)
    }
}
