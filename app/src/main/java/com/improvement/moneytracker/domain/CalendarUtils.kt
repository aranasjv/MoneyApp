package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min

object CalendarUtils {

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun monthEpochDayRange(month: YearMonth): LongRange {
        val start = month.atDay(1).toEpochDay()
        val end = month.atEndOfMonth().toEpochDay()
        return start..end
    }

    fun cycleKeyForDate(date: LocalDate, cycleStartDay: Int): String {
        val clampedStart = cycleStartDay.coerceIn(1, 28)
        val anchorMonth = if (date.dayOfMonth >= clampedStart) {
            YearMonth.from(date)
        } else {
            YearMonth.from(date).minusMonths(1)
        }
        return "%04d-%02d".format(anchorMonth.year, anchorMonth.monthValue)
    }

    fun currentCycleKey(cycleStartDay: Int, todayEpochDay: Long = todayEpochDay()): String =
        cycleKeyForDate(LocalDate.ofEpochDay(todayEpochDay), cycleStartDay)

    fun cycleDateRange(cycleKey: String, cycleStartDay: Int): LongRange {
        val ym = parseYearMonthOrDefault(cycleKey)
        val clampedStart = cycleStartDay.coerceIn(1, 28)
        val start = ym.atDay(min(clampedStart, ym.lengthOfMonth()))
        val nextYm = ym.plusMonths(1)
        val nextStart = nextYm.atDay(min(clampedStart, nextYm.lengthOfMonth()))
        val end = nextStart.minusDays(1)
        return start.toEpochDay()..end.toEpochDay()
    }

    fun previousCycleKey(cycleKey: String): String {
        val ym = parseYearMonthOrDefault(cycleKey).minusMonths(1)
        return "%04d-%02d".format(ym.year, ym.monthValue)
    }

    fun nextCycleKey(cycleKey: String): String {
        val ym = parseYearMonthOrDefault(cycleKey).plusMonths(1)
        return "%04d-%02d".format(ym.year, ym.monthValue)
    }

    fun remainingDaysInCycleInclusive(
        cycleRange: LongRange,
        todayEpochDay: Long = todayEpochDay()
    ): Int {
        if (todayEpochDay < cycleRange.first) {
            return max(1, (cycleRange.last - cycleRange.first + 1L).toInt())
        }
        return max(1, (cycleRange.last - todayEpochDay + 1L).toInt())
    }

    fun billDueEpochDayForCycle(
        dueDayOfMonth: Int,
        cycleKey: String,
        cycleStartDay: Int
    ): Long {
        val range = cycleDateRange(cycleKey, cycleStartDay)
        val startDate = LocalDate.ofEpochDay(range.first)
        val endDate = LocalDate.ofEpochDay(range.last)
        val clampedDue = dueDayOfMonth.coerceIn(1, 31)

        val candidateStartMonth = YearMonth.from(startDate).let { ym ->
            ym.atDay(min(clampedDue, ym.lengthOfMonth()))
        }
        if (!candidateStartMonth.isBefore(startDate) && !candidateStartMonth.isAfter(endDate)) {
            return candidateStartMonth.toEpochDay()
        }
        val candidateEndMonth = YearMonth.from(endDate).let { ym ->
            ym.atDay(min(clampedDue, ym.lengthOfMonth()))
        }
        return candidateEndMonth.toEpochDay().coerceIn(range.first, range.last)
    }

    fun evaluateBillStatus(
        bill: BillModel,
        currentCycleKey: String,
        cycleStartDay: Int,
        todayEpochDay: Long = todayEpochDay()
    ): Pair<BillStatus, Long> {
        val dueEpochDay = billDueEpochDayForCycle(bill.dueDayOfMonth, currentCycleKey, cycleStartDay)
        if (bill.lastPaidCycleKey == currentCycleKey) {
            return BillStatus.PAID to dueEpochDay
        }
        val daysUntilDue = dueEpochDay - todayEpochDay
        val status = when {
            daysUntilDue < 0L -> BillStatus.OVERDUE
            daysUntilDue <= bill.remindDaysBefore.coerceAtLeast(1).toLong() -> BillStatus.DUE_SOON
            else -> BillStatus.UPCOMING
        }
        return status to dueEpochDay
    }

    fun nextBillCycleKey(currentCycleKey: String, frequency: BillFrequency): String {
        val ym = parseYearMonthOrDefault(currentCycleKey)
        val next = when (frequency) {
            BillFrequency.MONTHLY -> ym.plusMonths(1)
            BillFrequency.QUARTERLY -> ym.plusMonths(3)
            BillFrequency.YEARLY -> ym.plusYears(1)
        }
        return "%04d-%02d".format(next.year, next.monthValue)
    }

    fun buildMonthGridCells(
        month: YearMonth,
        mondayFirst: Boolean = true
    ): List<LocalDate?> {
        val firstDay = month.atDay(1)
        val leadingEmpty = if (mondayFirst) {
            firstDay.dayOfWeek.value - 1
        } else {
            firstDay.dayOfWeek.value % 7
        }
        val daysInMonth = month.lengthOfMonth()
        val totalRaw = leadingEmpty + daysInMonth
        val trailingEmpty = (7 - (totalRaw % 7)) % 7

        val cells = ArrayList<LocalDate?>(totalRaw + trailingEmpty)
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(month.atDay(day))
        }
        repeat(trailingEmpty) { cells.add(null) }
        return cells
    }

    fun dayOfWeekNumber(epochDay: Long): Int =
        LocalDate.ofEpochDay(epochDay).dayOfWeek.value

    fun weekStartEpochDay(epochDay: Long): Long =
        LocalDate.ofEpochDay(epochDay)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .toEpochDay()

    private fun parseYearMonthOrDefault(cycleKey: String): YearMonth {
        return runCatching { YearMonth.parse(cycleKey) }
            .getOrElse { YearMonth.now() }
    }
}
