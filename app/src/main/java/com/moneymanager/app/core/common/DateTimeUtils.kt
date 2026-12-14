package com.moneymanager.app.core.common

import com.moneymanager.app.core.model.DateFormatPreference
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Consistent date/time formatting and parsing utilities.
 * - Storage dates use ISO-8601 local date (yyyy-MM-dd) for unambiguous calendar grouping.
 * - Storage timestamps use ISO-8601 UTC Instant strings.
 * - Display defaults to DD MMM YYYY and 12-hour clock format.
 */
object DateTimeUtils {

    private val displayTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    private val fullMonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)

    fun todayIso(): String = LocalDate.now().toString()

    fun nowUtcIso(): String = Instant.now().toString()

    fun parseLocalDate(isoDate: String): LocalDate? = try {
        LocalDate.parse(isoDate)
    } catch (_: Exception) {
        null
    }

    fun parseYearMonth(isoDate: String): YearMonth? =
        parseLocalDate(isoDate)?.let { YearMonth.from(it) }

    fun monthShardKey(yearMonth: YearMonth): String = yearMonth.toString() // e.g. "2026-12"

    fun monthShardKey(isoDate: String): String? = parseYearMonth(isoDate)?.toString()

    fun formatDate(
        isoDate: String,
        preference: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val date = parseLocalDate(isoDate) ?: return isoDate
        val formatter = DateTimeFormatter.ofPattern(preference.pattern, Locale.ENGLISH)
        return date.format(formatter)
    }

    fun formatDate(
        date: LocalDate,
        preference: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val formatter = DateTimeFormatter.ofPattern(preference.pattern, Locale.ENGLISH)
        return date.format(formatter)
    }

    fun formatShortDayMonth(isoDate: String): String {
        val date = parseLocalDate(isoDate) ?: return isoDate
        return date.format(dayMonthFormatter)
    }

    fun formatTime12Hour(utcInstantIso: String, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return try {
            val instant = Instant.parse(utcInstantIso)
            LocalDateTime.ofInstant(instant, zoneId).format(displayTimeFormatter)
        } catch (_: Exception) {
            ""
        }
    }

    fun formatDateTime(
        utcInstantIso: String,
        preference: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return try {
            val ldt = LocalDateTime.ofInstant(Instant.parse(utcInstantIso), zoneId)
            val datePart = ldt.toLocalDate().format(DateTimeFormatter.ofPattern(preference.pattern, Locale.ENGLISH))
            val timePart = ldt.format(displayTimeFormatter)
            "$datePart, $timePart"
        } catch (_: Exception) {
            utcInstantIso
        }
    }

    fun formatMonthYear(yearMonth: YearMonth, full: Boolean = false): String =
        yearMonth.format(if (full) fullMonthYearFormatter else monthYearFormatter)

    fun formatShortMonth(month: Int): String =
        YearMonth.of(2026, month.coerceIn(1, 12)).format(shortMonthFormatter)

    fun epochMillisToIsoDate(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate().toString()

    fun isoDateToUtcEpochMillis(isoDate: String): Long? =
        parseLocalDate(isoDate)?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()

    /**
     * Generates all YearMonth shard keys inclusive between startDate and endDate.
     */
    fun monthsBetween(startDate: LocalDate, endDate: LocalDate): List<String> {
        if (endDate.isBefore(startDate)) return emptyList()
        val result = mutableListOf<String>()
        var current = YearMonth.from(startDate)
        val last = YearMonth.from(endDate)
        while (!current.isAfter(last)) {
            result.add(current.toString())
            current = current.plusMonths(1)
        }
        return result
    }

    fun isValidTransactionDate(isoDate: String): Boolean {
        val date = parseLocalDate(isoDate) ?: return false
        val minDate = LocalDate.of(2000, 1, 1)
        val maxDate = LocalDate.now().plusYears(1)
        return !date.isBefore(minDate) && !date.isAfter(maxDate)
    }

    fun friendlyDateHeader(
        isoDate: String,
        preference: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
        today: LocalDate = LocalDate.now()
    ): String {
        val date = parseLocalDate(isoDate) ?: return isoDate
        return when (date) {
            today -> "Today · ${formatDate(date, preference)}"
            today.minusDays(1) -> "Yesterday · ${formatDate(date, preference)}"
            else -> formatDate(date, preference)
        }
    }
}
