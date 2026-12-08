package com.whatsfork.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Zero-allocation-per-call date/time formatting utilities for 120Hz Compose lists.
 * Uses [ThreadLocal] caches for [SimpleDateFormat] and [Calendar] so scrolling
 * [androidx.compose.foundation.lazy.LazyColumn]s never churn the heap on the UI thread.
 */
object FastTimeFormatter {
    private class LocaleAwareFormat(private val pattern: String) {
        private val local = object : ThreadLocal<Pair<Locale, SimpleDateFormat>>() {}

        fun format(timestampMs: Long, lowercase: Boolean = false): String {
            val locale = Locale.getDefault()
            val cached = local.get()
            val fmt = if (cached != null && cached.first == locale) {
                cached.second
            } else {
                SimpleDateFormat(pattern, locale).also { local.set(locale to it) }
            }
            val result = fmt.format(Date(timestampMs))
            return if (lowercase) result.lowercase(locale) else result
        }
    }

    private val time12h = LocaleAwareFormat("h:mm a")
    private val weekdayShort = LocaleAwareFormat("EEE")
    private val dayMonthShort = LocaleAwareFormat("d MMM")
    private val fullWeekdayDayMonth = LocaleAwareFormat("EEEE, d MMM")
    private val monthDayTime24 = LocaleAwareFormat("MMM d, HH:mm")
    private val monthFull = LocaleAwareFormat("MMMM")

    private val calA = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance()
    }
    private val calB = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance()
    }

    fun formatTime12hLower(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return time12h.format(timestampMs, lowercase = true)
    }

    fun formatTime12h(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return time12h.format(timestampMs, lowercase = false)
    }

    fun formatWeekdayShort(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return weekdayShort.format(timestampMs)
    }

    fun formatDayMonthShort(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return dayMonthShort.format(timestampMs)
    }

    fun formatFullWeekdayDayMonth(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return fullWeekdayDayMonth.format(timestampMs)
    }

    fun formatMonthDayTime24(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return monthDayTime24.format(timestampMs)
    }

    fun formatMonthFull(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return monthFull.format(timestampMs)
    }

    fun isSameLocalDay(aMs: Long, bMs: Long): Boolean {
        val ca = calA.get()!!
        val cb = calB.get()!!
        ca.timeInMillis = aMs
        cb.timeInMillis = bMs
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    fun formatRelativeChatListTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val now = calA.get()!!
        val then = calB.get()!!
        now.timeInMillis = System.currentTimeMillis()
        then.timeInMillis = timestampMs
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val dayDiff = if (sameYear) {
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
        } else {
            ((now.timeInMillis - then.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        }
        return when {
            sameYear && dayDiff == 0 -> formatTime12hLower(timestampMs)
            dayDiff == 1 -> "Yesterday"
            dayDiff in 2..6 -> formatWeekdayShort(timestampMs)
            else -> formatDayMonthShort(timestampMs)
        }
    }

    fun formatDayTimeDivider(tsMs: Long): String {
        if (tsMs <= 0L) return ""
        val now = calA.get()!!
        val then = calB.get()!!
        now.timeInMillis = System.currentTimeMillis()
        then.timeInMillis = tsMs
        val timeStr = formatTime12hLower(tsMs)
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> timeStr
            sameYear && dayDiff == 1 -> "Yesterday • $timeStr"
            else -> "${formatFullWeekdayDayMonth(tsMs)} • $timeStr"
        }
    }
}
