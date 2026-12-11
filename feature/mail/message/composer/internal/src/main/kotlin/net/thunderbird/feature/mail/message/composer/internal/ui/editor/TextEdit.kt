package net.thunderbird.feature.mail.message.composer.internal.ui.editor

/** Replacement of [removed] characters at [start] with [inserted] new characters. */
internal data class TextEdit(
    val start: Int,
    val removed: Int,
    val inserted: Int,
)
