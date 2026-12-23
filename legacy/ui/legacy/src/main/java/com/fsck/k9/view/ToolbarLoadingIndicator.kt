package com.fsck.k9.view

import android.os.SystemClock
import android.view.View
import androidx.core.view.isInvisible
import androidx.core.view.isVisible

/**
 * Shows and hides the loading indicator next to the title of a toolbar.
 *
 * Once visible, the indicator stays for at least [MIN_VISIBLE_MILLIS] so a very short sync doesn't make it flash. It
 * keeps its space while it's hidden, so the title doesn't change its width when a sync starts or ends.
 */
internal class ToolbarLoadingIndicator(private val view: View) {
    private var isShown = false
    private var shownAt = 0L
    private val fadeOut = Runnable { animateOut() }

    init {
        hideImmediately()
    }

    fun show() {
        view.removeCallbacks(fadeOut)
        if (isShown) return

        isShown = true
        shownAt = SystemClock.uptimeMillis()
        view.isVisible = true
        view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(ANIMATION_MILLIS).withEndAction(null)
    }

    fun hide() {
        if (!isShown) return

        val remainingMillis = shownAt + MIN_VISIBLE_MILLIS - SystemClock.uptimeMillis()
        view.removeCallbacks(fadeOut)
        view.postDelayed(fadeOut, remainingMillis.coerceAtLeast(0))
    }

    fun hideImmediately() {
        view.removeCallbacks(fadeOut)
        view.animate().cancel()
        isShown = false
        view.isInvisible = true
        view.scaleX = HIDDEN_SCALE
        view.scaleY = HIDDEN_SCALE
        view.alpha = 0f
    }

    private fun animateOut() {
        isShown = false
        view.animate().scaleX(HIDDEN_SCALE).scaleY(HIDDEN_SCALE).alpha(0f).setDuration(ANIMATION_MILLIS)
            .withEndAction { view.isInvisible = true }
    }

    companion object {
        const val MIN_VISIBLE_MILLIS = 700L
        private const val ANIMATION_MILLIS = 200L
        private const val HIDDEN_SCALE = 0.4f
    }
}
