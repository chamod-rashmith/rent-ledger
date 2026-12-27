package com.example.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure-Kotlin Gregorian date model compatible across API 24–37 without desugaring.
 * Stores calendar dates cleanly and converts to/from Unix epoch days (1970-01-01 = 0).
 */
data class LedgerDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<LedgerDate> {

    override fun compareTo(other: LedgerDate): Int =
        toEpochDay().compareTo(other.toEpochDay())

    fun toEpochDay(): Long {
        val y = if (month <= 2) year - 1 else year
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val m = month
        val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era.toLong() * 146097L + doe.toLong() - 719468L
    }

    fun toUtcMillis(): Long = toEpochDay() * MILLIS_PER_DAY

    fun plusMonths(monthsToAdd: Int): LedgerDate {
        val totalMonths = (year * 12 + (month - 1)) + monthsToAdd
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = daysInMonth(newYear, newMonth)
        return LedgerDate(newYear, newMonth, day.coerceAtMost(maxDay))
    }

    fun formatShort(): String = "${MONTH_SHORT[month - 1]} $day, $year"

    fun formatCompact(): String = "${MONTH_SHORT[month - 1]} $day"

    fun yearMonth(): YearMonthKey = YearMonthKey(year, month)

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L

        private val MONTH_SHORT = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )

        private val MONTH_FULL = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        fun today(): LedgerDate {
            val cal = Calendar.getInstance()
            return LedgerDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromEpochDay(epochDay: Long): LedgerDate {
            val z = epochDay + 719468L
            val era = if (z >= 0) z / 146097L else (z - 146096L) / 146097L
            val doe = (z - era * 146097L).toInt()
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val y = yoe + era.toInt() * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = if (mp < 10) mp + 3 else mp - 9
            val finalYear = if (m <= 2) y + 1 else y
            return LedgerDate(finalYear, m, d)
        }

        fun fromUtcMillis(utcMillis: Long): LedgerDate {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = utcMillis
            return LedgerDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 30
        }

        fun clampedDate(year: Int, month: Int, preferredDay: Int): LedgerDate {
            val safeMonth = month.coerceIn(1, 12)
            val maxDay = daysInMonth(year, safeMonth)
            return LedgerDate(year, safeMonth, preferredDay.coerceIn(1, maxDay))
        }

        fun daysBetween(start: LedgerDate, end: LedgerDate): Long =
            end.toEpochDay() - start.toEpochDay()

        fun monthFullName(month: Int): String = MONTH_FULL[(month - 1).coerceIn(0, 11)]

        fun monthShortName(month: Int): String = MONTH_SHORT[(month - 1).coerceIn(0, 11)]
    }
}

data class YearMonthKey(
    val year: Int,
    val month: Int, // 1..12
) : Comparable<YearMonthKey> {

    fun next(): YearMonthKey =
        if (month == 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)

    fun previous(): YearMonthKey =
        if (month == 1) YearMonthKey(year - 1, 12) else YearMonthKey(year, month - 1)

    fun minusMonths(count: Int): YearMonthKey {
        val total = (year * 12 + (month - 1)) - count
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        return YearMonthKey(newYear, newMonth)
    }

    fun formatFull(): String = "${LedgerDate.monthFullName(month)} $year"

    fun formatShort(): String = "${LedgerDate.monthShortName(month)} $year"

    fun monthShortLabel(): String = LedgerDate.monthShortName(month)

    fun firstDay(): LedgerDate = LedgerDate(year, month, 1)

    fun lastDay(): LedgerDate = LedgerDate(year, month, LedgerDate.daysInMonth(year, month))

    override fun compareTo(other: YearMonthKey): Int {
        val y = year.compareTo(other.year)
        return if (y != 0) y else month.compareTo(other.month)
    }

    companion object {
        fun current(): YearMonthKey = LedgerDate.today().yearMonth()
    }
}
