package com.mandor.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class RecapPeriodType(val labelId: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan"),
    CUSTOM("Rentang"),
}

data class DateRange(
    val startDate: String,
    val endDate: String,
)

object PeriodRangeCalculator {
    fun resolveRange(
        periodType: RecapPeriodType,
        anchorDate: LocalDate,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
        customStart: LocalDate = anchorDate,
        customEnd: LocalDate = anchorDate,
    ): DateRange = when (periodType) {
        RecapPeriodType.DAILY -> DateRange(
            startDate = anchorDate.toString(),
            endDate = anchorDate.toString(),
        )
        RecapPeriodType.WEEKLY -> {
            val start = anchorDate.with(TemporalAdjusters.previousOrSame(weekStartDay))
            val end = start.plusDays(6)
            DateRange(startDate = start.toString(), endDate = end.toString())
        }
        RecapPeriodType.MONTHLY -> {
            val start = anchorDate.withDayOfMonth(1)
            val end = anchorDate.withDayOfMonth(anchorDate.lengthOfMonth())
            DateRange(startDate = start.toString(), endDate = end.toString())
        }
        RecapPeriodType.CUSTOM -> {
            val orderedStart = if (customStart <= customEnd) customStart else customEnd
            val orderedEnd = if (customStart <= customEnd) customEnd else customStart
            DateRange(startDate = orderedStart.toString(), endDate = orderedEnd.toString())
        }
    }

    fun shiftAnchor(
        periodType: RecapPeriodType,
        anchorDate: LocalDate,
        step: Long,
    ): LocalDate = when (periodType) {
        RecapPeriodType.DAILY -> anchorDate.plusDays(step)
        RecapPeriodType.WEEKLY -> anchorDate.plusWeeks(step)
        RecapPeriodType.MONTHLY -> anchorDate.plusMonths(step)
        RecapPeriodType.CUSTOM -> anchorDate
    }

    fun parseWeekStartDay(raw: String): DayOfWeek =
        if (raw.equals("SUNDAY", ignoreCase = true)) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
}
