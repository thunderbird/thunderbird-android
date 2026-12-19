package net.thunderbird.feature.mail.message.composer.internal.domain.model

/**
 * Structured block-and-span rich-text document model for the Compose HTML message editor.
 */
internal data class RichTextDocument(
    val blocks: List<RichTextBlock> = listOf(RichTextBlock.emptyParagraph()),
) {
    fun isEmpty(): Boolean =
        blocks.isEmpty() || (blocks.size == 1 && blocks[0].text.isEmpty() && blocks[0].type == BlockType.Paragraph)

    fun hasRichFormatting(): Boolean =
        blocks.any { block ->
            block.type != BlockType.Paragraph || block.spans.isNotEmpty()
        }

    fun toPlainText(): String {
        if (blocks.isEmpty()) return ""
        var orderedCounter = 0
        return blocks.joinToString(separator = "\n") { block ->
            if (block.type == BlockType.NumberedListItem) {
                orderedCounter += 1
            } else {
                orderedCounter = 0
            }
            when (block.type) {
                BlockType.Paragraph,
                is BlockType.Heading,
                BlockType.CodeBlock,
                -> block.text

                BlockType.BulletListItem -> "• ${block.text}"

                BlockType.NumberedListItem -> "$orderedCounter. ${block.text}"

                BlockType.Blockquote -> block.text.lines().joinToString("\n") { line -> "> $line" }
            }
        }
    }

    companion object {
        fun fromPlainText(text: String): RichTextDocument {
            if (text.isEmpty()) {
                return RichTextDocument()
            }
            val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
            val blocks = normalized.split('\n').map { line ->
                RichTextBlock(
                    type = BlockType.Paragraph,
                    text = line,
                )
            }
            return RichTextDocument(blocks = blocks.ifEmpty { listOf(RichTextBlock.emptyParagraph()) })
        }
    }
}

internal data class RichTextBlock(
    val type: BlockType = BlockType.Paragraph,
    val text: String = "",
    val spans: List<InlineSpan> = emptyList(),
) {
    companion object {
        fun emptyParagraph(): RichTextBlock = RichTextBlock()
    }
}

internal sealed interface BlockType {
    data object Paragraph : BlockType
    data class Heading(val level: Int) : BlockType {
        init {
            require(level in MIN_HEADING_LEVEL..MAX_HEADING_LEVEL) {
                "Heading level must be between $MIN_HEADING_LEVEL and $MAX_HEADING_LEVEL, was $level"
            }
        }

        companion object {
            const val MIN_HEADING_LEVEL = 1
            const val MAX_HEADING_LEVEL = 3
        }
    }

    data object BulletListItem : BlockType
    data object NumberedListItem : BlockType
    data object Blockquote : BlockType
    data object CodeBlock : BlockType
}

internal data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyle,
) {
    init {
        require(start >= 0 && end >= start) {
            "Invalid span bounds: [$start, $end)"
        }
    }
}

internal sealed interface InlineStyle {
    data object Bold : InlineStyle
    data object Italic : InlineStyle
    data object Underline : InlineStyle
    data object Strikethrough : InlineStyle
    data object InlineCode : InlineStyle
    data class Link(val url: String) : InlineStyle
}
