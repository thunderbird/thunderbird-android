package com.fsck.k9.view

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class TitleTypefaceTest {
    @Test
    fun `isPartlySupportedByTitleTypeface() should return false for supported letters`() {
        assertThat("Größe façade Zażółć İstanbul žluťoučký".isPartlySupportedByTitleTypeface()).isFalse()
    }

    @Test
    fun `isPartlySupportedByTitleTypeface() should return false for scripts displayed entirely by the system`() {
        assertThat("Привет 你好 مرحبا".isPartlySupportedByTitleTypeface()).isFalse()
    }

    @Test
    fun `isPartlySupportedByTitleTypeface() should return true for languages with a few unsupported letters`() {
        val subjects = listOf("Cài đặt thư mới", "Știri și informații", "Ŝanĝoj", "Ləğv et", "Tieši ļoti", "Aɣul")

        subjects.forEach { subject ->
            assertThat(subject.isPartlySupportedByTitleTypeface(), name = subject).isTrue()
        }
    }
}
