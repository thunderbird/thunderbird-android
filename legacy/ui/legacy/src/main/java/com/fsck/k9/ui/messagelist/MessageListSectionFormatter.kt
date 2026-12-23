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

    /**
     * Creates a function that returns the section for a timestamp.
     *
     * Create a new one each time the message list is built. Formatting a date is slow and a list can contain thousands
     * of messages, so the title of each section is only formatted once per function.
     */
    fun createSectionProvider(): (timestamp: Long) -> MessageListSection {
        val timeZone = TimeZone.currentSystemDefault()
        val today = clock.now().toLocalDateTime(timeZone).date
        val sections = mutableMapOf<LocalDate, MessageListSection>()

        return { timestamp ->
            val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone).date
            val key = getKey(date, today)
            sections.getOrPut(key) { MessageListSection(key, title = formatTitle(timestamp, date, today)) }
        }
    }

    private fun getKey(date: LocalDate, today: LocalDate): LocalDate {
        return if (date.daysUntil(today) in 0 until DAYS_PER_WEEK) {
            date
        } else {
            // Day 1 of the month could also be a section of its own, so months use a year that no message has
            LocalDate(year = date.year + MONTH_KEY_YEAR_OFFSET, month = date.month, day = 1)
        }
    }

    private fun formatTitle(timestamp: Long, date: LocalDate, today: LocalDate): String {
        return when (date.daysUntil(today)) {
            in 0..1 -> formatRelativeDay(timestamp)
            in 2 until DAYS_PER_WEEK -> format(timestamp, FORMAT_SHOW_WEEKDAY)
            else -> {
                val yearFlag = if (date.year == today.year) FORMAT_NO_YEAR else FORMAT_SHOW_YEAR
                format(timestamp, FORMAT_SHOW_DATE or FORMAT_NO_MONTH_DAY or yearFlag)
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
