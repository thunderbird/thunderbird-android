package net.thunderbird.core.common.text.compat

/**
 * Corrects grapheme cluster boundaries produced by a [java.text.BreakIterator] that predates the Unicode 11 emoji
 * rules, such as the ICU on Android 7.x to 9 (API 24 to 28) or JDKs before 20.
 *
 * These implementations split ZWJ sequences, skin tone modifiers and tag sequences, and merge runs of regional
 * indicators into a single cluster. Implementations with the Unicode 9 or 10 rules (Android 8.x and 9) still split
 * ZWJ sequences with emoji that aren't on their fixed list of joinable emoji (e.g. 🐦‍🔥 or ❤️‍🔥), and skin tone
 * modifiers on newer emoji (e.g. 🫱🏻).
 *
 * Remove once minSdk is 29 or higher.
 */
internal object GraphemeClusterBoundariesCompat {

    /**
     * Returns the corrected [boundaries] of [text], so that emoji sequences are kept together and regional
     * indicators are paired into flags.
     */
    fun correct(text: String, boundaries: List<Int>): List<Int> {
        val joined = boundaries.filterIndexed { index, boundary ->
            index == 0 || index == boundaries.lastIndex || !text.isJoinedAt(boundary)
        }

        return buildList {
            add(joined.first())
            for (index in 1 until joined.size) {
                val start = joined[index - 1]
                val end = joined[index]
                addAll(text.regionalIndicatorPairBoundaries(start, end))
                add(end)
            }
        }
    }

    /**
     * Whether the clusters before and after [index] belong to the same emoji sequence.
     */
    private fun String.isJoinedAt(index: Int): Boolean {
        val codePoint = codePointAt(index)
        return this[index - 1] == ZERO_WIDTH_JOINER ||
            this[index] == ZERO_WIDTH_JOINER ||
            codePoint in EMOJI_MODIFIERS ||
            codePoint in TAGS
    }

    /**
     * Returns the boundaries between pairs of regional indicators at the start of the cluster from [start] to
     * [end].
     */
    private fun String.regionalIndicatorPairBoundaries(start: Int, end: Int): List<Int> = buildList {
        var index = start
        var count = 0
        while (index < end) {
            val codePoint = codePointAt(index)
            if (codePoint !in REGIONAL_INDICATORS) break
            if (count > 0 && count % 2 == 0) add(index)
            count++
            index += Character.charCount(codePoint)
        }
    }

    private const val ZERO_WIDTH_JOINER = '‍'
    private const val EMOJI_MODIFIER_FIRST = 0x1F3FB
    private const val EMOJI_MODIFIER_LAST = 0x1F3FF
    private const val TAG_FIRST = 0xE0020
    private const val TAG_LAST = 0xE007F
    private const val REGIONAL_INDICATOR_FIRST = 0x1F1E6
    private const val REGIONAL_INDICATOR_LAST = 0x1F1FF

    private val EMOJI_MODIFIERS = EMOJI_MODIFIER_FIRST..EMOJI_MODIFIER_LAST
    private val TAGS = TAG_FIRST..TAG_LAST
    private val REGIONAL_INDICATORS = REGIONAL_INDICATOR_FIRST..REGIONAL_INDICATOR_LAST
}
