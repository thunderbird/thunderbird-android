package com.fsck.k9.ui.messagelist

import android.os.Build
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isSameInstanceAs
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import kotlin.time.Instant
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.core.testing.TestClock
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val ZONE_ID = "Europe/Berlin"

@Config(qualifiers = "en", sdk = [Build.VERSION_CODES.S])
class MessageListSectionFormatterTest : RobolectricTest() {
    private val clock = TestClock()
    private val testSubject = MessageListSectionFormatter(
        context = RuntimeEnvironment.getApplication(),
        clock = clock,
    )
    private val originalTimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE_ID))
        // A Wednesday
        clock.changeTimeTo(Instant.fromEpochMilliseconds("2020-05-20T00:30".toEpochMillis()))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `section provider should use days for the last week and months for older messages`() {
        val timestamps = listOf(
            "2020-05-20T00:01",
            "2020-05-19T23:59",
            "2020-05-18T12:00",
            "2020-05-14T00:00",
            "2020-05-13T23:59",
            "2020-04-30T12:00",
            "2019-05-20T12:00",
        )

        val getSection = testSubject.createSectionProvider()

        val titles = timestamps.map { getSection(it.toEpochMillis()).title }

        assertThat(titles).isEqualTo(
            listOf("Today", "Yesterday", "Monday", "Thursday", "May", "April", "May 2019"),
        )
    }

    @Test
    fun `section provider should return same section for messages of the same day`() {
        val getSection = testSubject.createSectionProvider()

        val first = getSection("2020-05-19T00:00".toEpochMillis())
        val second = getSection("2020-05-19T23:59".toEpochMillis())

        assertThat(first).isEqualTo(second)
    }

    @Test
    fun `section provider should return same section for messages of the same month`() {
        val getSection = testSubject.createSectionProvider()

        val first = getSection("2020-03-01T00:00".toEpochMillis())
        val second = getSection("2020-03-31T23:59".toEpochMillis())

        assertThat(first).isEqualTo(second)
    }

    @Test
    fun `section provider should format title only once per section`() {
        val getSection = testSubject.createSectionProvider()

        val first = getSection("2020-03-01T00:00".toEpochMillis())
        val second = getSection("2020-03-31T23:59".toEpochMillis())

        assertThat(second.title).isSameInstanceAs(first.title)
    }

    @Test
    fun `section provider should use different keys for the first day of a month and the month`() {
        clock.changeTimeTo(Instant.fromEpochMilliseconds("2020-05-02T12:00".toEpochMillis()))

        val getSection = testSubject.createSectionProvider()

        val day = getSection("2020-05-01T12:00".toEpochMillis())
        val month = getSection("2020-05-30T12:00".toEpochMillis())

        assertThat(day.key).isNotEqualTo(month.key)
    }

    private fun String.toEpochMillis(): Long {
        return LocalDateTime.parse(this).atZone(ZoneId.of(ZONE_ID)).toInstant().toEpochMilli()
    }
}
