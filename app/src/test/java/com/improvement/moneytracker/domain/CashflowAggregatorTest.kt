package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionSplitModel
import com.improvement.moneytracker.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CashflowAggregatorTest {

    private val range = 100L..130L

    @Test
    fun `summarizeCycle excludes transfers and adjustments and offsets refunds`() {
        val txs = listOf(
            TransactionModel(
                id = 1L,
                type = TransactionType.INCOME,
                amountMinor = 3_000_000L,
                walletId = 1L,
                epochDay = 101L,
                timestampMillis = 1L
            ),
            TransactionModel(
                id = 2L,
                type = TransactionType.EXPENSE,
                amountMinor = 1_000_000L,
                walletId = 1L,
                categoryId = 10L,
                epochDay = 102L,
                timestampMillis = 2L
            ),
            TransactionModel(
                id = 3L,
                type = TransactionType.REFUND,
                amountMinor = 200_000L,
                walletId = 1L,
                categoryId = 10L,
                epochDay = 103L,
                timestampMillis = 3L
            ),
            TransactionModel(
                id = 4L,
                type = TransactionType.TRANSFER,
                amountMinor = 500_000L,
                walletId = 1L,
                toWalletId = 2L,
                epochDay = 104L,
                timestampMillis = 4L
            ),
            TransactionModel(
                id = 5L,
                type = TransactionType.ADJUSTMENT,
                amountMinor = -50_000L,
                walletId = 1L,
                epochDay = 105L,
                timestampMillis = 5L
            )
        )

        val summary = CashflowAggregator.summarizeCycle("2026-12", txs, range)

        assertEquals(3_000_000L, summary.incomeMinor)
        assertEquals(800_000L, summary.expenseMinor)
        assertEquals(200_000L, summary.refundOffsetMinor)
        assertEquals(2_200_000L, summary.netCashflowMinor)
        assertEquals(500_000L, summary.transferVolumeMinor)
        assertEquals(73, summary.savingsRatePct)
    }

    @Test
    fun `categoryBreakdown attributes split transaction lines accurately`() {
        val groceries = CategoryModel(
            id = 1L,
            name = "Groceries",
            type = CategoryType.EXPENSE,
            budgetGroup = BudgetGroup.NEEDS
        )
        val shopping = CategoryModel(
            id = 2L,
            name = "Shopping",
            type = CategoryType.EXPENSE,
            budgetGroup = BudgetGroup.WANTS
        )
        val splitTx = TransactionModel(
            id = 10L,
            type = TransactionType.EXPENSE,
            amountMinor = 150_000L,
            walletId = 1L,
            categoryId = 1L,
            epochDay = 105L,
            timestampMillis = 10L,
            splits = listOf(
                TransactionSplitModel(id = 1L, transactionId = 10L, categoryId = 1L, amountMinor = 110_000L),
                TransactionSplitModel(id = 2L, transactionId = 10L, categoryId = 2L, amountMinor = 40_000L)
            )
        )

        val breakdown = CashflowAggregator.categoryBreakdown(
            transactions = listOf(splitTx),
            categories = listOf(groceries, shopping),
            dateRange = range
        )

        assertEquals(2, breakdown.size)
        assertEquals("Groceries", breakdown[0].categoryName)
        assertEquals(110_000L, breakdown[0].spentMinor)
        assertEquals("Shopping", breakdown[1].categoryName)
        assertEquals(40_000L, breakdown[1].spentMinor)
    }

    @Test
    fun `computeBudgetProgress flags near limit and over budget properly`() {
        val cat = CategoryModel(id = 1L, name = "Food", type = CategoryType.EXPENSE)
        val budgets = listOf(
            BudgetModel(id = 1L, categoryId = 1L, cycleKey = "2026-12", limitMinor = 100_000L, alertThresholdPct = 80),
            BudgetModel(id = 2L, categoryId = null, cycleKey = "2026-12", limitMinor = 200_000L, alertThresholdPct = 80)
        )
        val txs = listOf(
            TransactionModel(
                id = 1L,
                type = TransactionType.EXPENSE,
                amountMinor = 85_000L,
                walletId = 1L,
                categoryId = 1L,
                epochDay = 110L,
                timestampMillis = 1L
            )
        )

        val progress = CashflowAggregator.computeBudgetProgress(budgets, listOf(cat), txs, range)
        val foodProgress = progress.first { it.budget.categoryId == 1L }
        val overallProgress = progress.first { it.budget.categoryId == null }

        assertTrue(foodProgress.isNearLimit)
        assertEquals(15_000L, foodProgress.remainingMinor)
        assertEquals(false, overallProgress.isNearLimit)
        assertEquals(115_000L, overallProgress.remainingMinor)
    }
}
