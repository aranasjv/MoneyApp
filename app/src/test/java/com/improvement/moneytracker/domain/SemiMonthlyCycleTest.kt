package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SemiMonthlyCycleTest {

    @Test
    fun `semi-monthly cycle keys split month into 1-15 (A) and 16-end (B)`() {
        val dec10 = LocalDate.of(2026, 12, 10)
        val dec15 = LocalDate.of(2026, 12, 15)
        val dec16 = LocalDate.of(2026, 12, 16)
        val dec31 = LocalDate.of(2026, 12, 31)

        val keyA = CalendarUtils.cycleKeyForDate(dec10, 1, PayCycleMode.SEMI_MONTHLY)
        val keyA15 = CalendarUtils.cycleKeyForDate(dec15, 1, PayCycleMode.SEMI_MONTHLY)
        val keyB16 = CalendarUtils.cycleKeyForDate(dec16, 1, PayCycleMode.SEMI_MONTHLY)
        val keyB31 = CalendarUtils.cycleKeyForDate(dec31, 1, PayCycleMode.SEMI_MONTHLY)

        assertEquals("2026-12-A", keyA)
        assertEquals("2026-12-A", keyA15)
        assertEquals("2026-12-B", keyB16)
        assertEquals("2026-12-B", keyB31)

        val rangeA = CalendarUtils.cycleDateRange("2026-12-A", 1, PayCycleMode.SEMI_MONTHLY)
        val rangeB = CalendarUtils.cycleDateRange("2026-12-B", 1, PayCycleMode.SEMI_MONTHLY)

        assertEquals(LocalDate.of(2026, 12, 1).toEpochDay(), rangeA.first)
        assertEquals(dec15.toEpochDay(), rangeA.last)
        assertEquals(dec16.toEpochDay(), rangeB.first)
        assertEquals(dec31.toEpochDay(), rangeB.last)

        assertEquals("2026-12-A", CalendarUtils.previousCycleKey("2026-12-B", PayCycleMode.SEMI_MONTHLY))
        assertEquals("2026-11-B", CalendarUtils.previousCycleKey("2026-12-A", PayCycleMode.SEMI_MONTHLY))
    }

    @Test
    fun `semi-monthly recurring dates follow 15th and month-end payday including February`() {
        val feb15 = LocalDate.of(2026, 2, 15).toEpochDay()
        val feb28 = LocalDate.of(2026, 2, 28).toEpochDay()
        val mar15 = LocalDate.of(2026, 3, 15).toEpochDay()
        val mar30 = LocalDate.of(2026, 3, 30).toEpochDay()

        assertEquals(feb28, CalendarUtils.nextRecurringEpochDay(feb15, RecurringFrequency.SEMI_MONTHLY))
        assertEquals(mar15, CalendarUtils.nextRecurringEpochDay(feb28, RecurringFrequency.SEMI_MONTHLY))
        assertEquals(mar30, CalendarUtils.nextRecurringEpochDay(mar15, RecurringFrequency.SEMI_MONTHLY))
    }

    @Test
    fun `budget rollover carries unused surplus from previous cycle`() {
        val cat = CategoryModel(id = 1L, name = "Food", type = CategoryType.EXPENSE)
        val prevRange = CalendarUtils.cycleDateRange("2026-12-A", 1, PayCycleMode.SEMI_MONTHLY)
        val currRange = CalendarUtils.cycleDateRange("2026-12-B", 1, PayCycleMode.SEMI_MONTHLY)

        val prevBudget = BudgetModel(id = 1L, categoryId = 1L, cycleKey = "2026-12-A", limitMinor = 300_000L, rolloverEnabled = true)
        val currBudget = BudgetModel(id = 2L, categoryId = 1L, cycleKey = "2026-12-B", limitMinor = 300_000L, rolloverEnabled = true)

        val txs = listOf(
            TransactionModel(
                id = 1L,
                type = TransactionType.EXPENSE,
                amountMinor = 220_000L, // ₱800 unused surplus
                walletId = 1L,
                categoryId = 1L,
                epochDay = prevRange.first + 2L,
                timestampMillis = 1L
            ),
            TransactionModel(
                id = 2L,
                type = TransactionType.EXPENSE,
                amountMinor = 310_000L, // > base 300k, but <= 380k with rollover
                walletId = 1L,
                categoryId = 1L,
                epochDay = currRange.first + 1L,
                timestampMillis = 2L
            )
        )

        val progress = CashflowAggregator.computeBudgetProgress(
            budgets = listOf(currBudget),
            categories = listOf(cat),
            transactions = txs,
            cycleRange = currRange,
            previousCycleBudgets = listOf(prevBudget),
            previousCycleRange = prevRange
        )

        assertEquals(1, progress.size)
        assertEquals(80_000L, progress[0].rolloverDeltaMinor)
        assertEquals(380_000L, progress[0].effectiveLimitMinor)
        assertEquals(70_000L, progress[0].remainingMinor)
        assertTrue(progress[0].isNearLimit)
        assertEquals(false, progress[0].isOverBudget)
    }
}
