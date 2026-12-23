package com.fsck.k9.view

import android.app.Activity
import android.view.View
import androidx.core.view.isVisible
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import net.thunderbird.core.android.testing.RobolectricTest
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLooper

class ToolbarLoadingIndicatorTest : RobolectricTest() {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val view = View(activity).also { activity.setContentView(it) }
    private val testSubject = ToolbarLoadingIndicator(view)

    @Test
    fun `indicator should be hidden initially`() {
        assertThat(view.isVisible).isFalse()
    }

    @Test
    fun `show should display the indicator`() {
        // Act
        testSubject.show()

        // Assert
        assertThat(view.isVisible).isTrue()
    }

    @Test
    fun `hide should keep the indicator visible for the minimum time`() {
        // Arrange
        testSubject.show()

        // Act
        testSubject.hide()
        advanceTimeBy(ToolbarLoadingIndicator.MIN_VISIBLE_MILLIS - 100)

        // Assert
        assertThat(view.isVisible).isTrue()
    }

    @Test
    fun `hide should hide the indicator after the minimum time`() {
        // Arrange
        testSubject.show()

        // Act
        testSubject.hide()
        advanceTimeBy(ToolbarLoadingIndicator.MIN_VISIBLE_MILLIS + 1000)

        // Assert
        assertThat(view.isVisible).isFalse()
    }

    @Test
    fun `show should cancel a pending hide`() {
        // Arrange
        testSubject.show()
        testSubject.hide()

        // Act
        testSubject.show()
        advanceTimeBy(ToolbarLoadingIndicator.MIN_VISIBLE_MILLIS + 1000)

        // Assert
        assertThat(view.isVisible).isTrue()
    }

    @Test
    fun `show should cancel a running fade-out`() {
        // Arrange
        testSubject.show()
        testSubject.hide()
        advanceTimeBy(ToolbarLoadingIndicator.MIN_VISIBLE_MILLIS + 50)

        // Act
        testSubject.show()
        advanceTimeBy(1000)

        // Assert
        assertThat(view.isVisible).isTrue()
    }

    @Test
    fun `hideImmediately should hide the indicator without delay`() {
        // Arrange
        testSubject.show()

        // Act
        testSubject.hideImmediately()

        // Assert
        assertThat(view.isVisible).isFalse()
    }

    private fun advanceTimeBy(millis: Long) {
        ShadowLooper.idleMainLooper(millis, TimeUnit.MILLISECONDS)
    }
}
