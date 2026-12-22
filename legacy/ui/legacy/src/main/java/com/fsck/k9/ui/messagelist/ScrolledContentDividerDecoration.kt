package com.fsck.k9.ui.messagelist

import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.ColorInt
import androidx.annotation.Px
import androidx.recyclerview.widget.RecyclerView

/**
 * Draws a line at the top of the list while content is scrolled underneath the app bar.
 *
 * `android:scrollIndicators` can't be used for this. The first item of the message list is the in-app notification
 * banner, which has no height when there's nothing to display. That's enough for [RecyclerView] to report that the list
 * is scrolled when it isn't.
 */
internal class ScrolledContentDividerDecoration(
    @ColorInt color: Int,
    @Px private val thickness: Int,
) : RecyclerView.ItemDecoration() {
    private val paint = Paint().apply { this.color = color }

    override fun onDrawOver(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val firstChild = parent.layoutManager?.getChildAt(0) ?: return
        val isScrolled = isContentScrolled(
            firstVisiblePosition = parent.getChildLayoutPosition(firstChild),
            firstVisibleTop = firstChild.top,
            contentTop = parent.paddingTop,
        )

        if (isScrolled) {
            val top = parent.paddingTop.toFloat()
            canvas.drawRect(0f, top, parent.width.toFloat(), top + thickness, paint)
        }
    }

    companion object {
        private const val FIRST_MESSAGE_POSITION = 1

        fun isContentScrolled(firstVisiblePosition: Int, firstVisibleTop: Int, contentTop: Int): Boolean {
            return firstVisiblePosition > FIRST_MESSAGE_POSITION || firstVisibleTop < contentTop
        }
    }
}
