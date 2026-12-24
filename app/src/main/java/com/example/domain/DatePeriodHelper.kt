package com.example.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

enum class PeriodType {
    DAILY,
    WEEKLY,
    MONTHLY
}

data class DateRange(
    val start: LocalDate,
    val end: LocalDate
) {
    val startIso: String get() = DatePeriodHelper.toIsoDate(start)
    val endIso: String get() = DatePeriodHelper.toIsoDate(end)
}

object DatePeriodHelper {
    private val UK_LOCALE = Locale.UK
    private val ISO_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE
    private val FULL_UK_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", UK_LOCALE)
    private val DAY_UK_DATE = DateTimeFormatter.ofPattern("EEE dd MMM yyyy", UK_LOCALE)
    private val SHORT_UK_DATE = DateTimeFormatter.ofPattern("EEE dd MMM", UK_LOCALE)
    private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", UK_LOCALE)
    private val TIME_24H = DateTimeFormatter.ofPattern("HH:mm", UK_LOCALE)
    private val FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm", UK_LOCALE)

    val zoneId: ZoneId get() = ZoneId.systemDefault()

    fun today(): LocalDate = LocalDate.now(zoneId)

    fun toIsoDate(date: LocalDate): String = date.format(ISO_FORMATTER)

    fun parseIsoDate(iso: String): LocalDate = runCatching {
        LocalDate.parse(iso.trim(), ISO_FORMATTER)
    }.getOrElse { today() }

    fun formatUkDate(iso: String): String = parseIsoDate(iso).format(FULL_UK_DATE)

    fun formatUkDate(date: LocalDate): String = date.format(FULL_UK_DATE)

    fun formatDayWithUkDate(date: LocalDate): String = date.format(DAY_UK_DATE)

    fun formatTime24h(time: LocalTime): String = time.format(TIME_24H)

    fun formatEpochTime24h(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime().format(TIME_24H)

    fun formatBackupTimestamp(dateTime: LocalDateTime = LocalDateTime.now(zoneId)): String =
        dateTime.format(FILE_TIMESTAMP)

    /** Weeks strictly run Monday 00:00 to Sunday 23:59. */
    fun weekStartMonday(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekEndSunday(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    fun rangeForPeriod(anchorDate: LocalDate, periodType: PeriodType): DateRange = when (periodType) {
        PeriodType.DAILY -> DateRange(anchorDate, anchorDate)
        PeriodType.WEEKLY -> DateRange(weekStartMonday(anchorDate), weekEndSunday(anchorDate))
        PeriodType.MONTHLY -> {
            val ym = YearMonth.from(anchorDate)
            DateRange(ym.atDay(1), ym.atEndOfMonth())
        }
    }

    fun stepPeriod(anchorDate: LocalDate, periodType: PeriodType, delta: Long): LocalDate = when (periodType) {
        PeriodType.DAILY -> anchorDate.plusDays(delta)
        PeriodType.WEEKLY -> anchorDate.plusWeeks(delta)
        PeriodType.MONTHLY -> anchorDate.plusMonths(delta)
    }

    fun formatPeriodLabel(anchorDate: LocalDate, periodType: PeriodType): String = when (periodType) {
        PeriodType.DAILY -> anchorDate.format(DAY_UK_DATE) // e.g., "Thu 24 Dec 2026"
        PeriodType.WEEKLY -> {
            val start = weekStartMonday(anchorDate)
            val end = weekEndSunday(anchorDate)
            "${start.format(SHORT_UK_DATE)} – ${end.format(DAY_UK_DATE)}"
        }
        PeriodType.MONTHLY -> anchorDate.format(MONTH_YEAR) // e.g., "December 2026"
    }

    /** UK Tax Year runs 6 April to 5 April inclusive. */
    fun currentUkTaxYearRange(today: LocalDate = today()): DateRange {
        val taxStartThisYear = LocalDate.of(today.year, Month.APRIL, 6)
        val start = if (today.isBefore(taxStartThisYear)) {
            LocalDate.of(today.year - 1, Month.APRIL, 6)
        } else {
            taxStartThisYear
        }
        val end = LocalDate.of(start.year + 1, Month.APRIL, 5)
        return DateRange(start, end)
    }

    fun toEpochMs(date: LocalDate, time: LocalTime): Long =
        LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()

    fun epochToLocalTime(epochMs: Long): LocalTime =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()

    fun formatGbp(amount: Double, showPlus: Boolean = false): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val sign = when {
            safe < -0.004 -> "-"
            showPlus && safe > 0.004 -> "+"
            else -> ""
        }
        return String.format(UK_LOCALE, "%s£%.2f", sign, abs(safe))
    }

    fun formatGbpPerHour(amount: Double, totalMinutes: Int): String {
        if (totalMinutes <= 0 || amount.isNaN() || amount.isInfinite()) return "£0.00/hr"
        val hourly = amount / (totalMinutes / 60.0)
        if (hourly.isNaN() || hourly.isInfinite()) return "£0.00/hr"
        return "${formatGbp(hourly)}/hr"
    }

    fun formatPencePerMile(pencePerMile: Double?): String {
        if (pencePerMile == null || pencePerMile.isNaN() || pencePerMile.isInfinite() || pencePerMile <= 0.0) {
            return "—"
        }
        return String.format(UK_LOCALE, "%.1fp/mi", pencePerMile)
    }

    fun formatDuration(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceAtLeast(0)
        val h = clamped / 60
        val m = clamped % 60
        return "${h}h ${m}m"
    }

    fun formatPercent(value: Double?): String {
        if (value == null || value.isNaN() || value.isInfinite()) return "—"
        return String.format(UK_LOCALE, "%.1f%%", value)
    }
}
