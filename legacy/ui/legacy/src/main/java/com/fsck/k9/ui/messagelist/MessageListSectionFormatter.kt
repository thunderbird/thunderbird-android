package com.fsck.k9.ui.messagelist

import android.content.Context
import android.text.format.DateUtils
import android.text.format.DateUtils.FORMAT_NO_MONTH_DAY
import android.text.format.DateUtils.FORMAT_NO_YEAR
import android.text.format.DateUtils.FORMAT_SHOW_DATE
import android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY
import android.text.format.DateUtils.FORMAT_SHOW_YEAR
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * Assigns messages to sections: one section per day for the last seven days, one per month for everything else.
 *
 * All titles come from the system, so they are available in every language.
 */
internal class MessageListSectionFormatter(
    private val context: Context,
    private val clock: Clock,
) {
    fun today(): LocalDate = clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    fun getSection(timestamp: Long): MessageListSection {
        val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault()).date
        val today = today()

        return when (date.daysUntil(today)) {
            in 0..1 -> MessageListSection(key = date, title = formatRelativeDay(timestamp))
            in 2 until DAYS_PER_WEEK -> MessageListSection(key = date, title = format(timestamp, FORMAT_SHOW_WEEKDAY))
            else -> {
                val yearFlag = if (date.year == today.year) FORMAT_NO_YEAR else FORMAT_SHOW_YEAR
                MessageListSection(
                    // Day 1 of the month could also be a section of its own, so months use a year that no message has
                    key = LocalDate(year = date.year + MONTH_KEY_YEAR_OFFSET, month = date.month, day = 1),
                    title = format(timestamp, FORMAT_SHOW_DATE or FORMAT_NO_MONTH_DAY or yearFlag),
                )
            }
        }
    }

    private fun formatRelativeDay(timestamp: Long): String {
        val now = clock.now().toEpochMilliseconds()
        return DateUtils.getRelativeTimeSpanString(timestamp, now, DateUtils.DAY_IN_MILLIS).toString().capitalize()
    }

    private fun format(timestamp: Long, flags: Int): String {
        return DateUtils.formatDateRange(context, timestamp, timestamp, flags).capitalize()
    }

    private fun String.capitalize(): String = replaceFirstChar { it.titlecase(Locale.getDefault()) }

    private companion object {
        private const val DAYS_PER_WEEK = 7
        private const val MONTH_KEY_YEAR_OFFSET = 100_000
    }
}
