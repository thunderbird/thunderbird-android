package com.fsck.k9.ui.messagelist.item

import android.content.res.Resources.Theme
import androidx.annotation.ColorInt
import com.fsck.k9.ui.resolveColorAttribute
import app.k9mail.core.ui.legacy.theme2.common.R as ThemeR
import androidx.appcompat.R as AppCompatR
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors

data class MessageViewHolderColors(
    @get:ColorInt
    val active: Int,
    @get:ColorInt
    val activeBackground: Int,
    @get:ColorInt
    val selected: Int,
    @get:ColorInt
    val selectedBackground: Int,
    @get:ColorInt
    val regular: Int,
    @get:ColorInt
    val regularBackground: Int,
    @get:ColorInt
    val read: Int,
    @get:ColorInt
    val readBackground: Int,
    @get:ColorInt
    val unread: Int,
    @get:ColorInt
    val unreadBackground: Int,
    @get:ColorInt
    val unreadDate: Int,
    @get:ColorInt
    val threadCountBackground: Int,
    @get:ColorInt
    val threadCountUnreadBackground: Int,
    @get:ColorInt
    val ripple: Int,
    @get:ColorInt
    val previewText: Int,
    @get:ColorInt
    val previewUnreadText: Int,
    @get:ColorInt
    val previewActiveText: Int,
    @get:ColorInt
    val previewSelectedText: Int,
) {
    companion object Companion {
        private const val UNREAD_BACKGROUND_TINT = 0.17f

        fun resolveColors(theme: Theme): MessageViewHolderColors {
            return MessageViewHolderColors(
                active = theme.resolveColorAttribute(MaterialR.attr.colorOnSurface),
                activeBackground = theme.resolveColorAttribute(MaterialR.attr.colorSurfaceContainerHighest),
                selected = theme.resolveColorAttribute(MaterialR.attr.colorOnSecondaryContainer),
                selectedBackground = theme.resolveColorAttribute(MaterialR.attr.colorSecondaryContainer),
                regular = theme.resolveColorAttribute(MaterialR.attr.colorOnSurface),
                regularBackground = theme.resolveColorAttribute(ThemeR.attr.colorCard),
                read = theme.resolveColorAttribute(MaterialR.attr.colorOnSurfaceVariant),
                readBackground = theme.resolveColorAttribute(MaterialR.attr.colorSurfaceContainerHigh),
                unread = theme.resolveColorAttribute(MaterialR.attr.colorOnSurface),
                unreadBackground = MaterialColors.layer(
                    theme.resolveColorAttribute(ThemeR.attr.colorCard),
                    theme.resolveColorAttribute(MaterialR.attr.colorPrimaryContainer),
                    UNREAD_BACKGROUND_TINT,
                ),
                unreadDate = theme.resolveColorAttribute(AppCompatR.attr.colorPrimary),
                threadCountBackground = theme.resolveColorAttribute(MaterialR.attr.colorSurfaceContainerHigh),
                threadCountUnreadBackground = theme.resolveColorAttribute(ThemeR.attr.colorCard),
                ripple = theme.resolveColorAttribute(AppCompatR.attr.colorControlHighlight),
                previewText = theme.resolveColorAttribute(MaterialR.attr.colorOutline),
                previewUnreadText = theme.resolveColorAttribute(MaterialR.attr.colorOnSurfaceVariant),
                previewActiveText = theme.resolveColorAttribute(MaterialR.attr.colorOnSurfaceVariant),
                previewSelectedText = theme.resolveColorAttribute(MaterialR.attr.colorOnSecondaryContainer),
            )
        }
    }
}
