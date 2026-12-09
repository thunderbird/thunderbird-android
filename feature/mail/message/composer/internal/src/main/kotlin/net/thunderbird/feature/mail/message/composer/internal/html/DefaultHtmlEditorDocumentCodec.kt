package net.thunderbird.feature.mail.message.composer.internal.html

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer
import net.thunderbird.feature.mail.message.composer.internal.domain.model.BlockType
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineSpan
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextDocument

/**
 * Bidirectional codec converting between sanitized HTML fragments and [RichTextDocument].
 */
internal class DefaultHtmlEditorDocumentCodec(
    private val sanitizer: HtmlMessageBodySanitizer,
) : HtmlEditorDocumentCodec {

    override fun parseHtml(html: String): HtmlParseResult {
        val sanitizedHtml = sanitizer.sanitize(html)
        val result = if (sanitizedHtml.isEmpty()) {
            HtmlParseResult(
                document = RichTextDocument(),
                sanitizedHtml = "",
                containsUnsupportedComplexHtml = false,
            )
        } else {
            val body = Ksoup.parseBodyFragment(sanitizedHtml).body()
            val containsUnsupportedComplexHtml = detectUnsupportedComplexHtml(body)
            val blocks = mutableListOf<RichTextBlock>()
            extractBlocks(container = body, outBlocks = blocks)
            val finalBlocks = blocks.ifEmpty { listOf(RichTextBlock.emptyParagraph()) }
            HtmlParseResult(
                document = RichTextDocument(blocks = finalBlocks),
                sanitizedHtml = sanitizedHtml,
                containsUnsupportedComplexHtml = containsUnsupportedComplexHtml,
            )
        }
        return result
    }

    override fun serializeToHtml(document: RichTextDocument): String {
        val blocks = document.blocks.ifEmpty { listOf(RichTextBlock.emptyParagraph()) }
        val builder = StringBuilder()
        var index = 0

        while (index < blocks.size) {
            val block = blocks[index]
            when (block.type) {
                BlockType.BulletListItem,
                BlockType.NumberedListItem,
                -> {
                    val listType = block.type
                    val listTag = if (listType == BlockType.BulletListItem) "ul" else "ol"
                    builder.append('<').append(listTag).append('>')
                    while (index < blocks.size && blocks[index].type == listType) {
                        builder.append("<li>")
                            .append(SpanSerializer.serializeBlockContent(blocks[index], convertNewlinesToBr = true))
                            .append("</li>")
                        index += 1
                    }
                    builder.append("</").append(listTag).append('>')
                }

                BlockType.Paragraph -> {
                    if (block.text.isEmpty() && block.spans.isEmpty()) {
                        builder.append("<p><br></p>")
                    } else {
                        builder.append("<p>")
                            .append(SpanSerializer.serializeBlockContent(block, convertNewlinesToBr = true))
                            .append("</p>")
                    }
                    index += 1
                }

                is BlockType.Heading -> {
                    builder.append("<h").append(block.type.level).append('>')
                        .append(SpanSerializer.serializeBlockContent(block, convertNewlinesToBr = true))
                        .append("</h").append(block.type.level).append('>')
                    index += 1
                }

                BlockType.Blockquote -> {
                    builder.append("<blockquote>")
                        .append(SpanSerializer.serializeBlockContent(block, convertNewlinesToBr = true))
                        .append("</blockquote>")
                    index += 1
                }

                BlockType.CodeBlock -> {
                    builder.append("<pre><code>")
                        .append(SpanSerializer.serializeBlockContent(block, convertNewlinesToBr = false))
                        .append("</code></pre>")
                    index += 1
                }
            }
        }

        return sanitizer.sanitize(builder.toString())
    }

    override fun htmlToPlainText(html: String): String {
        val parseResult = parseHtml(html)
        return if (parseResult.sanitizedHtml.isEmpty()) {
            ""
        } else {
            parseResult.document.toPlainText()
        }
    }

    private fun detectUnsupportedComplexHtml(body: Element): Boolean {
        if (body.select(UNSUPPORTED_COMPLEX_ELEMENTS_SELECTOR).isNotEmpty()) {
            return true
        }

        return body.select("[style]").any { element ->
            InlineStyleExtractor.parseCssDeclarations(element.attr("style"))
                .any { (property, value) -> !InlineStyleExtractor.isSupportedSimpleCssDeclaration(property, value) }
        }
    }

    private fun extractBlocks(container: Element, outBlocks: MutableList<RichTextBlock>) {
        val pendingInlineNodes = mutableListOf<Node>()

        for (child in container.childNodes()) {
            if (child is Element && child.normalName() in BLOCK_TAG_NAMES) {
                flushPendingInlineNodes(pendingInlineNodes, outBlocks)
                handleBlockElement(child, outBlocks)
            } else {
                pendingInlineNodes.add(child)
            }
        }

        flushPendingInlineNodes(pendingInlineNodes, outBlocks)
    }

    private fun flushPendingInlineNodes(
        pendingInlineNodes: MutableList<Node>,
        outBlocks: MutableList<RichTextBlock>,
    ) {
        if (pendingInlineNodes.isEmpty()) {
            return
        }
        val hasMeaningfulContent = pendingInlineNodes.any { node ->
            when (node) {
                is TextNode -> node.getWholeText().isNotBlank()
                is Element -> node.normalName() == "br" || node.text().isNotBlank()
                else -> false
            }
        }
        if (hasMeaningfulContent) {
            InlineStyleExtractor.appendInlineBlockGroup(pendingInlineNodes, outBlocks)
        }
        pendingInlineNodes.clear()
    }

    private fun handleBlockElement(element: Element, outBlocks: MutableList<RichTextBlock>) {
        when (val tagName = element.normalName()) {
            "p", "tr" -> outBlocks.add(
                InlineStyleExtractor.buildBlockFromNodes(
                    type = BlockType.Paragraph,
                    nodes = element.childNodes(),
                    preserveWhitespace = false,
                    initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(element),
                ),
            )

            "div" -> BlockElementExtractor.handleDivElement(element, outBlocks, ::extractBlocks)

            "h1", "h2", "h3", "h4", "h5", "h6" -> BlockElementExtractor.handleHeadingElement(
                tagName,
                element,
                outBlocks,
            )

            "ul", "ol" -> BlockElementExtractor.handleListElement(tagName, element, outBlocks)

            "blockquote" -> outBlocks.add(BlockElementExtractor.buildBlockquoteBlock(element, ::extractBlocks))

            "pre" -> BlockElementExtractor.handlePreBlock(element, outBlocks)

            "table", "thead", "tbody", "tfoot" -> extractBlocks(element, outBlocks)

            "hr" -> Unit
        }
    }

    private object BlockElementExtractor {
        fun handleDivElement(
            element: Element,
            outBlocks: MutableList<RichTextBlock>,
            extractNested: (Element, MutableList<RichTextBlock>) -> Unit,
        ) {
            val hasBlockChild = element.childElementsList().any { child -> child.normalName() in BLOCK_TAG_NAMES }
            if (hasBlockChild) {
                extractNested(element, outBlocks)
            } else {
                outBlocks.add(
                    InlineStyleExtractor.buildBlockFromNodes(
                        type = BlockType.Paragraph,
                        nodes = element.childNodes(),
                        preserveWhitespace = false,
                        initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(element),
                    ),
                )
            }
        }

        fun handleHeadingElement(tagName: String, element: Element, outBlocks: MutableList<RichTextBlock>) {
            val rawLevel = tagName.removePrefix("h").toIntOrNull() ?: BlockType.Heading.MIN_HEADING_LEVEL
            val level = rawLevel.coerceIn(BlockType.Heading.MIN_HEADING_LEVEL, BlockType.Heading.MAX_HEADING_LEVEL)
            outBlocks.add(
                InlineStyleExtractor.buildBlockFromNodes(
                    type = BlockType.Heading(level),
                    nodes = element.childNodes(),
                    preserveWhitespace = false,
                    initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(element),
                ),
            )
        }

        fun handleListElement(tagName: String, element: Element, outBlocks: MutableList<RichTextBlock>) {
            val itemType = if (tagName == "ul") BlockType.BulletListItem else BlockType.NumberedListItem
            val listItems = element.childElementsList().filter { child -> child.normalName() == "li" }
            if (listItems.isEmpty()) {
                outBlocks.add(
                    InlineStyleExtractor.buildBlockFromNodes(
                        type = itemType,
                        nodes = element.childNodes(),
                        preserveWhitespace = false,
                        initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(element),
                    ),
                )
            } else {
                for (item in listItems) {
                    outBlocks.add(
                        InlineStyleExtractor.buildBlockFromNodes(
                            type = itemType,
                            nodes = item.childNodes(),
                            preserveWhitespace = false,
                            initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(item),
                        ),
                    )
                }
            }
        }

        fun handlePreBlock(element: Element, outBlocks: MutableList<RichTextBlock>) {
            val childElements = element.childElementsList()
            val hasOnlySingleCodeChild = childElements.size == 1 &&
                childElements.first().normalName() == "code" &&
                element.textNodes().all { it.getWholeText().isBlank() }
            val contentNodes = if (hasOnlySingleCodeChild) {
                childElements.first().childNodes()
            } else {
                element.childNodes()
            }
            outBlocks.add(
                InlineStyleExtractor.buildBlockFromNodes(
                    type = BlockType.CodeBlock,
                    nodes = contentNodes,
                    preserveWhitespace = true,
                ),
            )
        }

        fun buildBlockquoteBlock(
            element: Element,
            extractNested: (Element, MutableList<RichTextBlock>) -> Unit,
        ): RichTextBlock {
            val hasBlockChildren = element.childElementsList().any { child -> child.normalName() in BLOCK_TAG_NAMES }
            if (!hasBlockChildren) {
                return InlineStyleExtractor.buildBlockFromNodes(
                    type = BlockType.Blockquote,
                    nodes = element.childNodes(),
                    preserveWhitespace = false,
                    initialStyles = InlineStyleExtractor.extractStyleAttributeOnly(element),
                )
            }

            val nestedBlocks = mutableListOf<RichTextBlock>()
            extractNested(element, nestedBlocks)
            val textBuilder = StringBuilder()
            val spans = mutableListOf<InlineSpan>()
            nestedBlocks.forEachIndexed { index, nested ->
                if (index > 0) {
                    textBuilder.append('\n')
                }
                val offset = textBuilder.length
                textBuilder.append(nested.text)
                for (span in nested.spans) {
                    spans.add(
                        InlineSpan(
                            start = span.start + offset,
                            end = span.end + offset,
                            style = span.style,
                        ),
                    )
                }
            }
            val text = textBuilder.toString()
            return RichTextBlock(
                type = BlockType.Blockquote,
                text = text,
                spans = SpanSerializer.coalesceSpans(spans, text.length),
            )
        }
    }

    private companion object {
        private const val UNSUPPORTED_COMPLEX_ELEMENTS_SELECTOR =
            "table, thead, tbody, tfoot, tr, td, th, img, hr"
        private val BLOCK_TAG_NAMES = setOf(
            "p",
            "div",
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            "ul",
            "ol",
            "blockquote",
            "pre",
            "table",
            "thead",
            "tbody",
            "tfoot",
            "tr",
            "hr",
        )
    }

    private object InlineStyleExtractor {
        private const val CSS_BOLD_WEIGHT = "700"
        private val WHITESPACE_REGEX = Regex("[ \\t\\r\\n]+")
        private val LEADING_FORMATTING_WS_REGEX = Regex("^[ \\t]*[\\r\\n][ \\t\\r\\n]*")
        private val TRAILING_FORMATTING_WS_REGEX = Regex("[ \\t\\r\\n]*[\\r\\n][ \\t]*$")

        fun appendInlineBlockGroup(
            pendingInlineNodes: List<Node>,
            outBlocks: MutableList<RichTextBlock>,
        ) {
            val onlyBreaks = pendingInlineNodes.all { node ->
                (node is Element && node.normalName() == "br") ||
                    (node is TextNode && node.getWholeText().isBlank())
            }
            if (onlyBreaks) {
                val breakCount = pendingInlineNodes.count { node -> node is Element && node.normalName() == "br" }
                repeat(breakCount) {
                    outBlocks.add(RichTextBlock.emptyParagraph())
                }
                return
            }

            val segment = mutableListOf<Node>()
            for (node in pendingInlineNodes) {
                if (node is Element && node.normalName() == "br") {
                    outBlocks.add(
                        buildBlockFromNodes(
                            type = BlockType.Paragraph,
                            nodes = segment,
                            preserveWhitespace = false,
                        ),
                    )
                    segment.clear()
                } else {
                    segment.add(node)
                }
            }
            val hasTrailingText = segment.any { node ->
                (node is TextNode && node.getWholeText().isNotBlank()) ||
                    (node is Element && node.text().isNotBlank())
            }
            if (hasTrailingText || outBlocks.isEmpty()) {
                outBlocks.add(
                    buildBlockFromNodes(
                        type = BlockType.Paragraph,
                        nodes = segment,
                        preserveWhitespace = false,
                    ),
                )
            }
        }

        fun buildBlockFromNodes(
            type: BlockType,
            nodes: List<Node>,
            preserveWhitespace: Boolean,
            initialStyles: List<InlineStyle> = emptyList(),
        ): RichTextBlock {
            val trimmedNodes = if (preserveWhitespace) {
                nodes
            } else {
                nodes.dropLastWhile { node -> node is Element && node.normalName() == "br" }
            }
            val textBuilder = StringBuilder()
            val rawSpans = mutableListOf<InlineSpan>()
            var lastChunkHadTrailingFormatWs = false
            for (node in trimmedNodes) {
                lastChunkHadTrailingFormatWs = appendInlineNode(
                    node = node,
                    activeStyles = initialStyles,
                    preserveWhitespace = preserveWhitespace,
                    textBuilder = textBuilder,
                    rawSpans = rawSpans,
                )
            }
            if (!preserveWhitespace && lastChunkHadTrailingFormatWs && textBuilder.endsWith(" ")) {
                textBuilder.deleteCharAt(textBuilder.lastIndex)
            }

            val text = textBuilder.toString()
            return RichTextBlock(
                type = type,
                text = text,
                spans = SpanSerializer.coalesceSpans(rawSpans, text.length),
            )
        }

        private fun appendInlineNode(
            node: Node,
            activeStyles: List<InlineStyle>,
            preserveWhitespace: Boolean,
            textBuilder: StringBuilder,
            rawSpans: MutableList<InlineSpan>,
        ): Boolean = when (node) {
            is TextNode -> appendTextNode(node, activeStyles, preserveWhitespace, textBuilder, rawSpans)
            is Element -> appendElementNode(node, activeStyles, preserveWhitespace, textBuilder, rawSpans)
            else -> false
        }

        private fun appendTextNode(
            node: TextNode,
            activeStyles: List<InlineStyle>,
            preserveWhitespace: Boolean,
            textBuilder: StringBuilder,
            rawSpans: MutableList<InlineSpan>,
        ): Boolean {
            val raw = node.getWholeText()
            if (preserveWhitespace) {
                appendStyledChunk(raw, activeStyles, textBuilder, rawSpans)
                return false
            }
            val atLineStart = textBuilder.isEmpty() || textBuilder.last() == '\n'
            val trimmedStart = if (atLineStart) LEADING_FORMATTING_WS_REGEX.replace(raw, "") else raw
            val hadTrailingFormatWs = TRAILING_FORMATTING_WS_REGEX.containsMatchIn(trimmedStart)
            val collapsed = WHITESPACE_REGEX.replace(trimmedStart, " ")
            val normalized = if (collapsed.startsWith(" ") && (atLineStart || textBuilder.endsWith(" "))) {
                collapsed.drop(1)
            } else {
                collapsed
            }
            appendStyledChunk(normalized, activeStyles, textBuilder, rawSpans)
            return hadTrailingFormatWs
        }

        private fun appendElementNode(
            node: Element,
            activeStyles: List<InlineStyle>,
            preserveWhitespace: Boolean,
            textBuilder: StringBuilder,
            rawSpans: MutableList<InlineSpan>,
        ): Boolean {
            if (node.normalName() == "br") {
                if (!preserveWhitespace && textBuilder.endsWith(" ")) {
                    textBuilder.deleteCharAt(textBuilder.lastIndex)
                }
                appendStyledChunk("\n", activeStyles, textBuilder, rawSpans)
                return false
            }
            val combinedStyles = activeStyles + extractElementStyles(node)
            var trailingWs = false
            for (child in node.childNodes()) {
                trailingWs = appendInlineNode(child, combinedStyles, preserveWhitespace, textBuilder, rawSpans)
            }
            return trailingWs
        }

        private fun appendStyledChunk(
            chunk: String,
            activeStyles: List<InlineStyle>,
            textBuilder: StringBuilder,
            rawSpans: MutableList<InlineSpan>,
        ) {
            if (chunk.isNotEmpty()) {
                val start = textBuilder.length
                textBuilder.append(chunk)
                val end = textBuilder.length
                for (style in activeStyles) {
                    rawSpans.add(InlineSpan(start = start, end = end, style = style))
                }
            }
        }

        fun parseCssDeclarations(styleAttr: String): List<Pair<String, String>> =
            styleAttr.split(';')
                .mapNotNull { declaration ->
                    val trimmed = declaration.trim()
                    val colonIndex = trimmed.indexOf(':')
                    if (colonIndex > 0) {
                        val property = trimmed.substring(0, colonIndex).trim().lowercase()
                        val value = trimmed.substring(colonIndex + 1).trim().lowercase()
                        property to value
                    } else if (trimmed.isNotEmpty()) {
                        trimmed.lowercase() to ""
                    } else {
                        null
                    }
                }

        fun isSupportedSimpleCssDeclaration(property: String, value: String): Boolean =
            when (property) {
                "font-weight" -> value == "bold" || value == CSS_BOLD_WEIGHT

                "font-style" -> value == "italic"

                "text-decoration",
                "text-decoration-line",
                -> {
                    val tokens = value.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
                    tokens.isNotEmpty() && tokens.all { token -> token == "underline" || token == "line-through" }
                }

                else -> false
            }

        fun extractStyleAttributeOnly(element: Element): List<InlineStyle> {
            if (!element.hasAttr("style")) {
                return emptyList()
            }
            val styles = mutableListOf<InlineStyle>()
            for ((property, value) in parseCssDeclarations(element.attr("style"))) {
                addCssInlineStyles(property, value, styles)
            }
            return styles
        }

        fun extractElementStyles(element: Element): List<InlineStyle> {
            val styles = mutableListOf<InlineStyle>()
            when (element.normalName()) {
                "b", "strong" -> styles.add(InlineStyle.Bold)

                "i", "em" -> styles.add(InlineStyle.Italic)

                "u", "ins" -> styles.add(InlineStyle.Underline)

                "s", "strike", "del" -> styles.add(InlineStyle.Strikethrough)

                "code" -> styles.add(InlineStyle.InlineCode)

                "a" -> {
                    val href = element.attr("href").trim()
                    if (href.isNotEmpty()) {
                        styles.add(InlineStyle.Link(href))
                    }
                }
            }

            if (element.hasAttr("style")) {
                styles.addAll(extractStyleAttributeOnly(element))
            }
            return styles
        }

        private fun addCssInlineStyles(property: String, value: String, styles: MutableList<InlineStyle>) {
            when (property) {
                "font-weight" -> if (value == "bold" || value == CSS_BOLD_WEIGHT) {
                    styles.add(InlineStyle.Bold)
                }

                "font-style" -> if (value == "italic") {
                    styles.add(InlineStyle.Italic)
                }

                "text-decoration",
                "text-decoration-line",
                -> {
                    val tokens = value.split(WHITESPACE_REGEX)
                    if ("underline" in tokens) {
                        styles.add(InlineStyle.Underline)
                    }
                    if ("line-through" in tokens) {
                        styles.add(InlineStyle.Strikethrough)
                    }
                }
            }
        }
    }

    private object SpanSerializer {
        private const val STYLE_ORDER_LINK = 0
        private const val STYLE_ORDER_BOLD = 1
        private const val STYLE_ORDER_ITALIC = 2
        private const val STYLE_ORDER_UNDERLINE = 3
        private const val STYLE_ORDER_STRIKETHROUGH = 4
        private const val STYLE_ORDER_CODE = 5

        fun serializeBlockContent(block: RichTextBlock, convertNewlinesToBr: Boolean): String {
            val text = block.text
            val spans = coalesceSpans(block.spans, text.length)
            if (text.isEmpty() || spans.isEmpty()) {
                return escapeHtmlText(text, convertNewlinesToBr)
            }

            val boundaries = sortedSetOf(0, text.length)
            for (span in spans) {
                boundaries.add(span.start)
                boundaries.add(span.end)
            }
            val points = boundaries.toList()

            val result = StringBuilder()
            val openSpans = mutableListOf<InlineSpan>()

            for (i in 0 until points.size - 1) {
                val segmentStart = points[i]
                val segmentEnd = points[i + 1]
                val activeAtSegment = spans.filter { span -> span.start <= segmentStart && span.end >= segmentEnd }
                updateOpenSpanStack(activeAtSegment, openSpans, result)
                result.append(escapeHtmlText(text.substring(segmentStart, segmentEnd), convertNewlinesToBr))
            }

            while (openSpans.isNotEmpty()) {
                val closed = openSpans.removeAt(openSpans.lastIndex)
                result.append(closingTag(closed.style))
            }

            return result.toString()
        }

        private fun updateOpenSpanStack(
            activeAtSegment: List<InlineSpan>,
            openSpans: MutableList<InlineSpan>,
            result: StringBuilder,
        ) {
            // Close from top of stack down to the earliest span that does not continue into this segment.
            val firstClosingIndex = openSpans.indexOfFirst { openSpan -> openSpan !in activeAtSegment }
            val spansToReopen = mutableListOf<InlineSpan>()
            if (firstClosingIndex >= 0) {
                while (openSpans.size > firstClosingIndex) {
                    val closed = openSpans.removeAt(openSpans.lastIndex)
                    result.append(closingTag(closed.style))
                    if (closed in activeAtSegment) {
                        spansToReopen.add(closed)
                    }
                }
            }

            for (reopen in spansToReopen.asReversed()) {
                result.append(openingTag(reopen.style))
                openSpans.add(reopen)
            }

            val newlyOpened = activeAtSegment
                .filter { span -> span !in openSpans }
                .sortedWith(compareBy<InlineSpan>({ -it.end }, { styleSortOrder(it.style) }))
            for (open in newlyOpened) {
                result.append(openingTag(open.style))
                openSpans.add(open)
            }
        }

        fun coalesceSpans(spans: List<InlineSpan>, textLength: Int): List<InlineSpan> {
            if (spans.isEmpty() || textLength <= 0) {
                return emptyList()
            }

            val normalized = spans.mapNotNull { span ->
                val start = span.start.coerceIn(0, textLength)
                val end = span.end.coerceIn(0, textLength)
                if (end > start) {
                    InlineSpan(start = start, end = end, style = span.style)
                } else {
                    null
                }
            }

            val merged = mutableListOf<InlineSpan>()
            for ((style, styleSpans) in normalized.groupBy { it.style }) {
                val sorted = styleSpans.sortedWith(compareBy({ it.start }, { it.end }))
                var currentStart = sorted.first().start
                var currentEnd = sorted.first().end
                for (index in 1 until sorted.size) {
                    val next = sorted[index]
                    if (next.start <= currentEnd) {
                        currentEnd = maxOf(currentEnd, next.end)
                    } else {
                        merged.add(InlineSpan(start = currentStart, end = currentEnd, style = style))
                        currentStart = next.start
                        currentEnd = next.end
                    }
                }
                merged.add(InlineSpan(start = currentStart, end = currentEnd, style = style))
            }

            return merged.sortedWith(
                compareBy<InlineSpan>(
                    { it.start },
                    { -it.end },
                    { styleSortOrder(it.style) },
                ),
            )
        }

        private fun openingTag(style: InlineStyle): String = when (style) {
            InlineStyle.Bold -> "<strong>"
            InlineStyle.Italic -> "<em>"
            InlineStyle.Underline -> "<u>"
            InlineStyle.Strikethrough -> "<s>"
            InlineStyle.InlineCode -> "<code>"
            is InlineStyle.Link -> """<a href="${escapeHtmlText(style.url, convertNewlinesToBr = false)}">"""
        }

        private fun closingTag(style: InlineStyle): String = when (style) {
            InlineStyle.Bold -> "</strong>"
            InlineStyle.Italic -> "</em>"
            InlineStyle.Underline -> "</u>"
            InlineStyle.Strikethrough -> "</s>"
            InlineStyle.InlineCode -> "</code>"
            is InlineStyle.Link -> "</a>"
        }

        private fun styleSortOrder(style: InlineStyle): Int = when (style) {
            is InlineStyle.Link -> STYLE_ORDER_LINK
            InlineStyle.Bold -> STYLE_ORDER_BOLD
            InlineStyle.Italic -> STYLE_ORDER_ITALIC
            InlineStyle.Underline -> STYLE_ORDER_UNDERLINE
            InlineStyle.Strikethrough -> STYLE_ORDER_STRIKETHROUGH
            InlineStyle.InlineCode -> STYLE_ORDER_CODE
        }

        private fun escapeHtmlText(text: String, convertNewlinesToBr: Boolean): String {
            val builder = StringBuilder(text.length)
            for (char in text) {
                when (char) {
                    '&' -> builder.append("&amp;")
                    '<' -> builder.append("&lt;")
                    '>' -> builder.append("&gt;")
                    '"' -> builder.append("&quot;")
                    '\n' -> if (convertNewlinesToBr) builder.append("<br>") else builder.append('\n')
                    else -> builder.append(char)
                }
            }
            return builder.toString()
        }
    }
}
