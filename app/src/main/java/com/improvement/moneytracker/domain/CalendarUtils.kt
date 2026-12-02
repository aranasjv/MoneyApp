package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.RecurringFrequency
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

    fun cycleKeyForDate(
        date: LocalDate,
        cycleStartDay: Int,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): String {
        if (payCycleMode == PayCycleMode.SEMI_MONTHLY) {
            val half = if (date.dayOfMonth <= 15) "A" else "B"
            return "%04d-%02d-%s".format(date.year, date.monthValue, half)
        }
        val clampedStart = cycleStartDay.coerceIn(1, 28)
        val anchorMonth = if (date.dayOfMonth >= clampedStart) {
            YearMonth.from(date)
        } else {
            YearMonth.from(date).minusMonths(1)
        }
        return "%04d-%02d".format(anchorMonth.year, anchorMonth.monthValue)
    }

    fun currentCycleKey(
        cycleStartDay: Int,
        todayEpochDay: Long = todayEpochDay(),
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): String = cycleKeyForDate(LocalDate.ofEpochDay(todayEpochDay), cycleStartDay, payCycleMode)

    fun cycleDateRange(
        cycleKey: String,
        cycleStartDay: Int,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): LongRange {
        if (payCycleMode == PayCycleMode.SEMI_MONTHLY || cycleKey.endsWith("-A") || cycleKey.endsWith("-B")) {
            val basePart = cycleKey.substringBeforeLast("-", missingDelimiterValue = cycleKey)
            val ym = parseYearMonthOrDefault(basePart)
            return when {
                cycleKey.endsWith("-A") -> ym.atDay(1).toEpochDay()..ym.atDay(15).toEpochDay()
                cycleKey.endsWith("-B") -> ym.atDay(16).toEpochDay()..ym.atEndOfMonth().toEpochDay()
                else -> ym.atDay(1).toEpochDay()..ym.atEndOfMonth().toEpochDay()
            }
        }
        val ym = parseYearMonthOrDefault(cycleKey)
        val clampedStart = cycleStartDay.coerceIn(1, 28)
        val start = ym.atDay(min(clampedStart, ym.lengthOfMonth()))
        val nextYm = ym.plusMonths(1)
        val nextStart = nextYm.atDay(min(clampedStart, nextYm.lengthOfMonth()))
        val end = nextStart.minusDays(1)
        return start.toEpochDay()..end.toEpochDay()
    }

    fun previousCycleKey(
        cycleKey: String,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): String {
        if (payCycleMode == PayCycleMode.SEMI_MONTHLY || cycleKey.endsWith("-A") || cycleKey.endsWith("-B")) {
            val basePart = cycleKey.substringBeforeLast("-", missingDelimiterValue = cycleKey)
            val ym = parseYearMonthOrDefault(basePart)
            return if (cycleKey.endsWith("-B")) {
                "%04d-%02d-A".format(ym.year, ym.monthValue)
            } else {
                val prev = ym.minusMonths(1)
                "%04d-%02d-B".format(prev.year, prev.monthValue)
            }
        }
        val ym = parseYearMonthOrDefault(cycleKey).minusMonths(1)
        return "%04d-%02d".format(ym.year, ym.monthValue)
    }

    fun nextCycleKey(
        cycleKey: String,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): String {
        if (payCycleMode == PayCycleMode.SEMI_MONTHLY || cycleKey.endsWith("-A") || cycleKey.endsWith("-B")) {
            val basePart = cycleKey.substringBeforeLast("-", missingDelimiterValue = cycleKey)
            val ym = parseYearMonthOrDefault(basePart)
            return if (cycleKey.endsWith("-A")) {
                "%04d-%02d-B".format(ym.year, ym.monthValue)
            } else {
                val next = ym.plusMonths(1)
                "%04d-%02d-A".format(next.year, next.monthValue)
            }
        }
        val ym = parseYearMonthOrDefault(cycleKey).plusMonths(1)
        return "%04d-%02d".format(ym.year, ym.monthValue)
    }

    fun nextRecurringEpochDay(currentEpochDay: Long, frequency: RecurringFrequency): Long {
        val date = LocalDate.ofEpochDay(currentEpochDay)
        return when (frequency) {
            RecurringFrequency.DAILY -> date.plusDays(1).toEpochDay()
            RecurringFrequency.WEEKLY -> date.plusWeeks(1).toEpochDay()
            RecurringFrequency.BI_WEEKLY -> date.plusWeeks(2).toEpochDay()
            RecurringFrequency.SEMI_MONTHLY -> {
                val monthEndPayday = min(30, date.lengthOfMonth())
                when {
                    date.dayOfMonth < 15 -> date.withDayOfMonth(15).toEpochDay()
                    date.dayOfMonth < monthEndPayday -> date.withDayOfMonth(monthEndPayday).toEpochDay()
                    else -> date.plusMonths(1).withDayOfMonth(15).toEpochDay()
                }
            }
            RecurringFrequency.MONTHLY -> date.plusMonths(1).toEpochDay()
        }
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
        cycleStartDay: Int,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): Long {
        val range = cycleDateRange(cycleKey, cycleStartDay, payCycleMode)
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
        todayEpochDay: Long = todayEpochDay(),
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): Pair<BillStatus, Long> {
        val dueEpochDay = billDueEpochDayForCycle(
            dueDayOfMonth = bill.dueDayOfMonth,
            cycleKey = currentCycleKey,
            cycleStartDay = cycleStartDay,
            payCycleMode = payCycleMode
        )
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
        val base = currentCycleKey.substringBeforeLast("-", missingDelimiterValue = currentCycleKey)
        val ym = parseYearMonthOrDefault(base)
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
