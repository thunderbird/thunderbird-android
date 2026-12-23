package com.fsck.k9.ui.messagelist

import assertk.assertThat
import assertk.assertions.containsExactly
import net.thunderbird.core.android.testing.RobolectricTest
import org.junit.Test

class PausableLiveDataTest : RobolectricTest() {
    private val testSubject = PausableLiveData<String>()
    private val observedValues = mutableListOf<String>()

    @Test
    fun `values should be held back while paused`() {
        // Arrange
        testSubject.observeForever(observedValues::add)
        testSubject.value = "first"

        // Act
        testSubject.pause()
        testSubject.value = "second"

        // Assert
        assertThat(observedValues).containsExactly("first")
    }

    @Test
    fun `resume() should publish only the most recent value`() {
        // Arrange
        testSubject.observeForever(observedValues::add)
        testSubject.value = "first"
        testSubject.pause()
        testSubject.value = "second"
        testSubject.value = "third"

        // Act
        testSubject.resume()

        // Assert
        assertThat(observedValues).containsExactly("first", "third")
    }

    @Test
    fun `resume() should not publish anything without a new value`() {
        // Arrange
        testSubject.observeForever(observedValues::add)
        testSubject.value = "first"
        testSubject.pause()

        // Act
        testSubject.resume()

        // Assert
        assertThat(observedValues).containsExactly("first")
    }

    @Test
    fun `first value should be published while paused`() {
        // Arrange
        testSubject.observeForever(observedValues::add)
        testSubject.pause()

        // Act
        testSubject.value = "first"

        // Assert
        assertThat(observedValues).containsExactly("first")
    }
}
