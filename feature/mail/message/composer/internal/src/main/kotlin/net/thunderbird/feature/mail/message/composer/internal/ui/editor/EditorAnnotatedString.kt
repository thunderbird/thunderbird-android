package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle
import net.thunderbird.feature.mail.message.composer.internal.domain.model.RichTextBlock

internal data class EditorSpanColors(
    val link: Color,
    val codeBackground: Color,
)

/**
 * Styles each run of equally formatted text once, so that underline and strikethrough can be combined.
 */
internal fun RichTextBlock.toAnnotatedString(colors: EditorSpanColors): AnnotatedString = buildAnnotatedString {
    append(text)
    val boundaries = spans.flatMap { listOf(it.start, it.end) }
        .map { it.coerceAtMost(text.length) }
        .distinct()
        .sorted()

    boundaries.zipWithNext { start, end ->
        val styles = spans.filter { it.start <= start && it.end >= end }.map { it.style }
        if (styles.isNotEmpty()) {
            addStyle(styles.toSpanStyle(colors), start, end)
        }
    }
}

private fun List<InlineStyle>.toSpanStyle(colors: EditorSpanColors): SpanStyle {
    val isLink = any { it is InlineStyle.Link }
    val isCode = InlineStyle.InlineCode in this
    val decorations = listOfNotNull(
        TextDecoration.Underline.takeIf { isLink || InlineStyle.Underline in this },
        TextDecoration.LineThrough.takeIf { InlineStyle.Strikethrough in this },
    )

    return SpanStyle(
        color = if (isLink) colors.link else Color.Unspecified,
        fontWeight = FontWeight.Bold.takeIf { InlineStyle.Bold in this },
        fontStyle = FontStyle.Italic.takeIf { InlineStyle.Italic in this },
        fontFamily = FontFamily.Monospace.takeIf { isCode },
        background = if (isCode) colors.codeBackground else Color.Unspecified,
        textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
    )
}
