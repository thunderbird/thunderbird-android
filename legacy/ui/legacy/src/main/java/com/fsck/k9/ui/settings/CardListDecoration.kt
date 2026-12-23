package com.fsck.k9.ui.settings

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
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
    @Px private val innerCornerRadius: Int,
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
        view.outlineProvider = CardOutlineProvider(cornerRadius, innerCornerRadius, isFirst, isLast)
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
        outlineProvider.draw(canvas, view, cardPaint)
        canvas.restoreToCount(saveCount)
    }

    private companion object {
        private const val OPAQUE = 255
    }
}

/**
 * An outline can only have the same radius for all corners. For items at the start or end of a card, the corners facing
 * other items stay square when clipping. They are only rounded when drawing the background.
 */
private class CardOutlineProvider(
    private val cornerRadius: Int,
    private val innerCornerRadius: Int,
    private val isFirst: Boolean,
    private val isLast: Boolean,
) : ViewOutlineProvider() {
    private val path = Path()

    override fun getOutline(view: View, outline: Outline) {
        val radius = if (isFirst || isLast) cornerRadius else innerCornerRadius
        val top = if (isLast && !isFirst) -cornerRadius else 0
        val bottom = if (isFirst && !isLast) view.height + cornerRadius else view.height
        outline.setRoundRect(0, top, view.width, bottom, radius.toFloat())
    }

    fun draw(canvas: Canvas, view: View, paint: Paint) {
        val topRadius = (if (isFirst) cornerRadius else innerCornerRadius).toFloat()
        val bottomRadius = (if (isLast) cornerRadius else innerCornerRadius).toFloat()
        val radii = FloatArray(CORNER_VALUES) { index ->
            if (index < CORNER_VALUES / 2) topRadius else bottomRadius
        }

        path.rewind()
        path.addRoundRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), radii, Path.Direction.CW)
        canvas.drawPath(path, paint)
    }

    private companion object {
        private const val CORNER_VALUES = 8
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
            innerCornerRadius = resources.getDimensionPixelSize(R.dimen.settingsCardInnerCornerRadius),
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
