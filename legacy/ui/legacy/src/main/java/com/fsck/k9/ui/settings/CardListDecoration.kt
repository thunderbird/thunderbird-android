package com.fsck.k9.ui.settings

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.ViewOutlineProvider
import androidx.annotation.ColorInt
import androidx.annotation.Px
import androidx.core.view.updatePadding
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import app.k9mail.core.ui.legacy.theme2.common.R as ThemeR
import com.fsck.k9.ui.R
import com.fsck.k9.ui.resolveColorAttribute

/**
 * Displays consecutive list items as a card with rounded corners. Headers separate the cards from each other.
 *
 * @param isHeader Whether the item at the given adapter position is displayed directly on the page.
 */
internal class CardListDecoration(
    @ColorInt cardColor: Int,
    @Px private val cornerRadius: Int,
    @Px private val gap: Int,
    private val isHeader: (position: Int) -> Boolean,
) : RecyclerView.ItemDecoration() {
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val position = parent.getChildAdapterPosition(view)
        if (position == RecyclerView.NO_POSITION) return

        if (isHeader(position)) {
            view.clipToOutline = false
            return
        }

        val isFirst = position == 0 || isHeader(position - 1)
        val isLast = position == state.itemCount - 1 || isHeader(position + 1)
        view.outlineProvider = CardOutlineProvider(cornerRadius, isFirst, isLast)
        view.clipToOutline = true
        outRect.bottom = if (isLast) 0 else gap
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        for (index in 0 until parent.childCount) {
            val view = parent.getChildAt(index)
            val outlineProvider = view.outlineProvider
            if (outlineProvider is CardOutlineProvider && view.clipToOutline) {
                drawCard(canvas, view, outlineProvider)
            }
        }
    }

    private fun drawCard(canvas: Canvas, view: View, outlineProvider: CardOutlineProvider) {
        cardPaint.alpha = (view.alpha * OPAQUE).toInt()
        val saveCount = canvas.save()
        canvas.translate(view.x, view.y)
        canvas.clipRect(0, 0, view.width, view.height)
        outlineProvider.draw(canvas, view, cardPaint)
        canvas.restoreToCount(saveCount)
    }

    private companion object {
        private const val OPAQUE = 255
    }
}

/**
 * An outline can only have the same radius for all corners. To keep corners square the rectangle is extended beyond the
 * bounds of the view.
 */
private class CardOutlineProvider(
    private val cornerRadius: Int,
    private val isFirst: Boolean,
    private val isLast: Boolean,
) : ViewOutlineProvider() {
    private fun getTop() = if (isFirst) 0 else -cornerRadius
    private fun getBottom(view: View) = if (isLast) view.height else view.height + cornerRadius

    override fun getOutline(view: View, outline: Outline) {
        outline.setRoundRect(0, getTop(), view.width, getBottom(view), cornerRadius.toFloat())
    }

    fun draw(canvas: Canvas, view: View, paint: Paint) {
        val radius = cornerRadius.toFloat()
        canvas.drawRoundRect(
            0f,
            getTop().toFloat(),
            view.width.toFloat(),
            getBottom(view).toFloat(),
            radius,
            radius,
            paint,
        )
    }
}

/**
 * Displays the items of this list as cards on top of the page background.
 */
internal fun RecyclerView.displayAsCards(isHeader: (position: Int) -> Boolean) {
    val margin = resources.getDimensionPixelSize(R.dimen.settingsCardMargin)
    clipToPadding = false
    updatePadding(left = margin, right = margin, bottom = margin)
    addItemDecoration(
        CardListDecoration(
            cardColor = context.theme.resolveColorAttribute(ThemeR.attr.colorCard),
            cornerRadius = resources.getDimensionPixelSize(R.dimen.settingsCardCornerRadius),
            gap = resources.getDimensionPixelSize(R.dimen.settingsCardGap),
            isHeader = isHeader,
        ),
    )
}

/**
 * Displays each category of the preference screen as a card.
 */
// PreferenceGroupAdapter is the only way to find out which preference is displayed at an adapter position
@SuppressLint("RestrictedApi")
internal fun PreferenceFragmentCompat.displayPreferencesAsCards() {
    setDivider(null)
    listView.displayAsCards { position ->
        val adapter = listView.adapter as? PreferenceGroupAdapter
        adapter?.getItem(position) is PreferenceCategory
    }
}
