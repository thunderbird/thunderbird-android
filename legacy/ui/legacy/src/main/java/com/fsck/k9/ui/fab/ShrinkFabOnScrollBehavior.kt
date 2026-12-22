package com.fsck.k9.ui.fab

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import com.fsck.k9.ui.R
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

/**
 * Reduces the floating action button to its icon while scrolling down and brings the label back when scrolling up.
 *
 * Unlike hiding the button this keeps its action available at any scroll position. The label is never shown when the
 * parent is too narrow for it, e.g. in split-screen mode on a small display.
 */
class ShrinkFabOnScrollBehavior(context: Context, attributes: AttributeSet) :
    CoordinatorLayout.Behavior<ExtendedFloatingActionButton>(context, attributes) {

    override fun onAttachedToLayoutParams(params: CoordinatorLayout.LayoutParams) {
        if (params.dodgeInsetEdges == Gravity.NO_GRAVITY) {
            // Move out of the way of snackbars
            params.dodgeInsetEdges = Gravity.BOTTOM
        }
    }

    override fun onLayoutChild(
        parent: CoordinatorLayout,
        child: ExtendedFloatingActionButton,
        layoutDirection: Int,
    ): Boolean {
        if (child.isExtended && !child.hasSpaceForLabel(parent)) {
            child.post { child.shrink() }
        }

        return false
    }

    override fun onStartNestedScroll(
        coordinatorLayout: CoordinatorLayout,
        child: ExtendedFloatingActionButton,
        directTargetChild: View,
        target: View,
        axes: Int,
        type: Int,
    ): Boolean = axes and ViewCompat.SCROLL_AXIS_VERTICAL != 0

    override fun onNestedScroll(
        coordinatorLayout: CoordinatorLayout,
        child: ExtendedFloatingActionButton,
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
        consumed: IntArray,
    ) {
        if (dyConsumed > 0) {
            child.shrink()
        } else if (dyConsumed < 0 && child.hasSpaceForLabel(coordinatorLayout)) {
            child.extend()
        }
    }

    private fun ExtendedFloatingActionButton.hasSpaceForLabel(parent: View): Boolean {
        val spaceAroundLabel = resources.getDimensionPixelSize(R.dimen.floatingActionButtonSpaceAroundLabel)
        return paint.measureText(text.toString()) + spaceAroundLabel <= parent.width
    }
}
