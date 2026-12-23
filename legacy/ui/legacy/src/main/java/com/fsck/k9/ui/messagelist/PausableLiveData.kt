package com.fsck.k9.ui.messagelist

import androidx.lifecycle.MediatorLiveData

/**
 * A [MediatorLiveData] that can hold back updates while the UI thread is needed for something else, e.g. an animation.
 *
 * The first value is never held back, so observers waiting for something to display don't have to wait any longer.
 */
internal class PausableLiveData<T : Any> : MediatorLiveData<T>() {
    private var isPaused = false
    private var pendingValue: T? = null

    override fun setValue(value: T?) {
        if (isPaused && isInitialized) {
            pendingValue = value
        } else {
            super.setValue(value)
        }
    }

    fun pause() {
        isPaused = true
    }

    /**
     * Publishes the most recent value that was held back, if there is one.
     */
    fun resume() {
        isPaused = false

        val value = pendingValue ?: return
        pendingValue = null
        super.setValue(value)
    }
}
