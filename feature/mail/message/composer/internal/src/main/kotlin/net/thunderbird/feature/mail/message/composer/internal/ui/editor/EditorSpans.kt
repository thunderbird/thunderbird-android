package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineSpan
import net.thunderbird.feature.mail.message.composer.internal.domain.model.InlineStyle

/**
 * Determines what changed between [oldText] and [newText]. [newCursor] disambiguates edits inside runs of equal
 * characters, because an edit usually ends where the cursor is.
 */
internal fun computeTextEdit(oldText: String, newText: String, newCursor: Int): TextEdit {
    val maxCommon = minOf(oldText.length, newText.length)
    val maxSuffix = (newText.length - newCursor).coerceIn(0, maxCommon)
    var suffix = 0
    while (suffix < maxSuffix && oldText[oldText.lastIndex - suffix] == newText[newText.lastIndex - suffix]) {
        suffix++
    }
    if (suffix > 0 && isSplitSurrogateAt(oldText, oldText.length - suffix, newText, newText.length - suffix)) {
        suffix--
    }
    var prefix = 0
    while (prefix < maxCommon - suffix && oldText[prefix] == newText[prefix]) {
        prefix++
    }
    if (prefix > 0 && isSplitSurrogateAt(oldText, prefix, newText, prefix)) {
        prefix--
    }
    return TextEdit(
        start = prefix,
        removed = oldText.length - prefix - suffix,
        inserted = newText.length - prefix - suffix,
    )
}

private fun isSplitSurrogateAt(oldText: String, oldIndex: Int, newText: String, newIndex: Int): Boolean {
    val splitInOld = oldIndex in 1 until oldText.length &&
        oldText[oldIndex - 1].isHighSurrogate() &&
        oldText[oldIndex].isLowSurrogate()
    val splitInNew = newIndex in 1 until newText.length &&
        newText[newIndex - 1].isHighSurrogate() &&
        newText[newIndex].isLowSurrogate()
    return splitInOld || splitInNew
}

/** Moves, shrinks and splits spans according to [edit]. Inserted text gets exactly [insertedStyles]. */
internal fun List<InlineSpan>.applyEdit(edit: TextEdit, insertedStyles: Set<InlineStyle>): List<InlineSpan> {
    val removeEnd = edit.start + edit.removed
    val insertEnd = edit.start + edit.inserted

    fun afterRemoval(position: Int): Int = when {
        position <= edit.start -> position
        position >= removeEnd -> position - edit.removed
        else -> edit.start
    }

    val shifted = flatMap { span ->
        val start = afterRemoval(span.start)
        val end = afterRemoval(span.end)
        when {
            end <= start -> emptyList()

            edit.inserted == 0 || end <= edit.start -> listOf(InlineSpan(start, end, span.style))

            start >= edit.start -> listOf(InlineSpan(start + edit.inserted, end + edit.inserted, span.style))

            else -> listOf(
                InlineSpan(start, edit.start, span.style),
                InlineSpan(insertEnd, end + edit.inserted, span.style),
            )
        }
    }
    val added = if (edit.inserted > 0) {
        insertedStyles.map { InlineSpan(edit.start, insertEnd, it) }
    } else {
        emptyList()
    }
    return (shifted + added).normalized()
}

/** Removes empty spans and merges overlapping or adjacent spans of the same style. */
internal fun List<InlineSpan>.normalized(): List<InlineSpan> =
    filter { it.end > it.start }
        .groupBy { it.style }
        .flatMap { (_, spans) ->
            spans.sortedBy { it.start }.fold(emptyList<InlineSpan>()) { merged, span ->
                val last = merged.lastOrNull()
                if (last != null && span.start <= last.end) {
                    merged.dropLast(1) + last.copy(end = maxOf(last.end, span.end))
                } else {
                    merged + span
                }
            }
        }
        .sortedWith(compareBy({ it.start }, { it.end }))

/** Returns the part of the spans inside `[from, to)`, relative to [from]. */
internal fun List<InlineSpan>.slice(from: Int, to: Int): List<InlineSpan> = mapNotNull { span ->
    val start = maxOf(span.start, from)
    val end = minOf(span.end, to)
    if (end > start) InlineSpan(start - from, end - from, span.style) else null
}

internal fun List<InlineSpan>.removeStyles(
    from: Int,
    to: Int,
    predicate: (InlineStyle) -> Boolean = { true },
): List<InlineSpan> = flatMap { span ->
    if (!predicate(span.style) || span.end <= from || span.start >= to) {
        listOf(span)
    } else {
        listOfNotNull(
            if (span.start < from) span.copy(end = from) else null,
            if (span.end > to) span.copy(start = to) else null,
        )
    }
}

internal fun List<InlineSpan>.stylesCovering(from: Int, to: Int): Set<InlineStyle> =
    normalized().filter { it.start <= from && it.end >= to }.map { it.style }.toSet()

/** Styles text typed at [caret] continues with. Links aren't extended past their end. */
internal fun List<InlineSpan>.stylesInheritedAt(caret: Int): Set<InlineStyle> = filter { span ->
    val isLink = span.style is InlineStyle.Link
    when {
        caret == 0 -> !isLink && span.start == 0 && span.end > 0
        isLink -> span.start < caret && span.end > caret
        else -> span.start < caret && span.end >= caret
    }
}.map { it.style }.toSet()

internal fun Set<InlineStyle>.toggledBy(other: Set<InlineStyle>): Set<InlineStyle> = (this - other) + (other - this)
