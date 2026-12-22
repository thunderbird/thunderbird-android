package net.thunderbird.components.ui.bolt.theme.default

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.util.Locale
import net.thunderbird.components.ui.bolt.R

// The brand typeface lacks letters of these languages. Avoid mixing typefaces within a word.
private val UNSUPPORTED_LANGUAGES = setOf("az", "eo", "kab", "lv", "ro", "vi")

internal actual val titleFontFamily: FontFamily = if (Locale.getDefault().language in UNSUPPORTED_LANGUAGES) {
    FontFamily.SansSerif
} else {
    FontFamily(Font(resId = R.font.metropolis_semibold, weight = FontWeight.SemiBold))
}
