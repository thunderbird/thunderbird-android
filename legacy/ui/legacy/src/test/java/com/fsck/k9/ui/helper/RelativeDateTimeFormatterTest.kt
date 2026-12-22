package com.fsck.k9.ui.helper

import android.os.Build
import android.os.SystemClock
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import kotlin.time.Instant
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.core.preference.display.visualSettings.message.list.MessageListDateTimeFormat
import net.thunderbird.core.testing.TestClock
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(
    qualifiers = "en",
    sdk = [Build.VERSION_CODES.S],
)
class RelativeDateTimeFormatterTest : RobolectricTest() {

    private val context = RuntimeEnvironment.getApplication().applicationContext
    private val clock = TestClock()
    private val dateTimeFormatter = RelativeDateTimeFormatter(context, clock)

    private val contextualDateTimeFormat = MessageListDateTimeFormat.Contextual
    private val fullDateTimeFormat = MessageListDateTimeFormat.Full

    private val zoneId = "Europe/Berlin"

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(zoneId))
    }

    @Test
    fun inFiveMinutesOnNextDay_shouldReturnDay() {
        setClockTo("2020-05-17T23:58")
        val date = "2020-05-18T00:03".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("May 18")
    }

    @Test
    fun oneMinuteAgo_shouldReturnTime() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-17T15:41".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("3:41 PM")
    }

    @Test
    fun belowDate_shouldReturnTimeForLastSevenDaysAndDayForOlderDates() {
        setClockTo("2020-05-17T15:42")
        val dates = listOf(
            "2020-05-17T15:41",
            "2020-05-16T09:00",
            "2020-05-11T09:00",
            "2020-05-10T09:00",
            "2019-11-14T09:00",
        )

        val displayDates = dates.map { date ->
            dateTimeFormatter.formatDate(date.toEpochMillis(), contextualDateTimeFormat, isShownBelowDate = true)
        }

        assertThat(displayDates).isEqualTo(listOf("3:41 PM", "9:00 AM", "9:00 AM", "May 10", "Nov 14"))
    }

    @Test
    fun oneMinuteAgoFullDate_shouldReturnFullDate() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-17T15:41".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, fullDateTimeFormat)

        assertThat(displayDate).isEqualTo("5/17/2020, 3:41 PM")
    }

    @Test
    fun sixHoursAgo_shouldReturnTime() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-17T09:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("9:42 AM")
    }

    @Test
    fun sixHoursAgoFull_shouldReturnFullDateTime() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-17T09:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, fullDateTimeFormat)

        assertThat(displayDate).isEqualTo("5/17/2020, 9:42 AM")
    }

    @Test
    fun yesterday_shouldReturnWeekday() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-16T15:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("Sat")
    }

    @Test
    fun sixDaysAgo_shouldReturnWeekday() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-11T09:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("Mon")
    }

    @Test
    fun sixDaysAndTwentyHours_shouldReturnDay() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-10T17:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("May 10")
    }

    @Test
    fun sevenDaysAndTwoHours_shouldReturnDay() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-10T13:42".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("May 10")
    }

    @Test
    fun startOfYear_shouldReturnDay() {
        setClockTo("2020-05-17T15:42")
        val date = LocalDate.parse("2020-01-01").atStartOfDay().toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("Jan 1")
    }

    @Test
    fun endOfLastYear_shouldReturnDate() {
        setClockTo("2020-05-17T15:42")
        val date = LocalDateTime.parse("2019-12-31T23:59").toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, contextualDateTimeFormat)

        assertThat(displayDate).isEqualTo("12/31/2019")
    }

    @Test
    fun endOfLastYearFull_shouldReturnDateAndTime() {
        setClockTo("2020-05-17T15:42")
        val date = LocalDateTime.parse("2019-12-31T23:59").toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, fullDateTimeFormat)

        assertThat(displayDate).isEqualTo("12/31/2019, 11:59 PM")
    }

    @Test
    fun oneMinuteAgo_shouldReturnISODate() {
        setClockTo("2020-05-17T15:42")
        val date = "2020-05-17T15:41".toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, MessageListDateTimeFormat.ISO)

        assertThat(displayDate).isEqualTo("2020-05-17 15:41")
    }

    @Test
    fun endOfLastYear_shouldReturnISODate() {
        setClockTo("2020-05-17T15:42")
        val date = LocalDateTime.parse("2019-12-31T23:59").toEpochMillis()

        val displayDate = dateTimeFormatter.formatDate(date, MessageListDateTimeFormat.ISO)

        assertThat(displayDate).isEqualTo("2019-12-31 23:59")
    }

    private fun setClockTo(time: String) {
        val dateTime = LocalDateTime.parse(time)
        val timeInMillis = dateTime.toEpochMillis()
        SystemClock.setCurrentTimeMillis(timeInMillis) // Is handled by ShadowSystemClock
        clock.changeTimeTo(Instant.fromEpochMilliseconds(timeInMillis))
    }

    private fun String.toEpochMillis() = LocalDateTime.parse(this).toEpochMillis()

    private fun LocalDateTime.toEpochMillis() = this.atZone(ZoneId.of(zoneId)).toInstant().toEpochMilli()
}
