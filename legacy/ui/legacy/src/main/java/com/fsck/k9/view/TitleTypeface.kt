@file:JvmName("TitleTypeface")

package com.fsck.k9.view

/**
 * Whether the typeface used for titles would only cover some letters of a word in this text.
 *
 * Missing letters are displayed using the system typeface. That's fine for text in a script the title typeface doesn't
 * support at all, but in languages that need only a few unsupported letters it leads to words in two typefaces.
 */
fun CharSequence.isPartlySupportedByTitleTypeface(): Boolean = any { character ->
    PARTLY_SUPPORTED_RANGES.any { range -> character in range }
}

private val PARTLY_SUPPORTED_RANGES = listOf(
    // Esperanto
    '\u0108'..'\u0109',
    '\u011C'..'\u011D',
    // Maltese
    '\u0120'..'\u0121',
    // Esperanto
    '\u0124'..'\u0125',
    // Maltese
    '\u0126'..'\u0127',
    // Esperanto
    '\u0134'..'\u0135',
    // Latvian
    '\u013B'..'\u013C',
    // Esperanto
    '\u015C'..'\u015D',
    '\u016C'..'\u016D',
    // Azerbaijani, Kabyle, Vietnamese, Romanian
    '\u0180'..'\u024F',
    '\u0250'..'\u02AF',
    // Combining marks
    '\u0300'..'\u036F',
    // Vietnamese and others
    '\u1E00'..'\u1EFF',
)
