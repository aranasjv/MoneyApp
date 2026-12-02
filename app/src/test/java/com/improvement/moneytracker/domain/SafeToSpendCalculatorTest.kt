package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeToSpendCalculatorTest {

    private val cycleRange = 100L..109L // 10-day window for simple arithmetic

    private fun tx(
        type: TransactionType,
        amountMinor: Long,
        epochDay: Long,
        walletId: Long = 1L
    ) = TransactionModel(
        id = 0L,
        type = type,
        amountMinor = amountMinor,
        walletId = walletId,
        epochDay = epochDay,
        timestampMillis = epochDay * 86_400_000L
    )

    @Test
    fun `budget mode computes stable daily allowance from start-of-today baseline`() {
        val budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 1_000_000L) // ₱10,000
        val bills = listOf(
            BillWithComputedStatus(
                bill = BillModel(id = 1L, name = "Meralco", amountMinor = 200_000L, walletId = 1L, categoryId = 1L),
                status = BillStatus.DUE_SOON,
                dueEpochDay = 107L,
                daysUntilDue = 2L
            )
        )
        val txs = listOf(
            tx(TransactionType.EXPENSE, 300_000L, 101L), // prior spend ₱3,000
            tx(TransactionType.EXPENSE, 50_000L, 105L)   // today spend ₱500
        )
        // today = 105 -> remaining days inclusive = 109 - 105 + 1 = 5 days
        // available before today = 10,000 - 3,000 - 2,000 = 5,000 -> dailyAllowance = 1,000 (100_000)
        val summary = SafeToSpendCalculator.calculate(
            transactions = txs,
            wallets = emptyList(),
            overallBudget = budget,
            bills = bills,
            cycleRange = cycleRange,
            todayEpochDay = 105L
        )

        assertFalse(summary.isLiquidCashFallback)
        assertEquals(5, summary.remainingDaysInCycle)
        assertEquals(100_000L, summary.dailyAllowanceMinor)
        assertEquals(50_000L, summary.todaySpendMinor)
        assertEquals(50_000L, summary.remainingTodayMinor)
        assertEquals(0.5f, summary.todaySpendRatio, 0.001f)
        assertEquals(DailySpendStatus.ON_TRACK, summary.status)
    }

    @Test
    fun `transfers are excluded from daily spend and refunds offset spend`() {
        val budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 500_000L) // ₱5,000
        val txs = listOf(
            tx(TransactionType.TRANSFER, 200_000L, 109L),
            tx(TransactionType.EXPENSE, 120_000L, 109L),
            tx(TransactionType.REFUND, 20_000L, 109L)
        )
        // Final day of cycle -> remainingDays = 1
        // Net spend today = 120_000 - 20_000 = 100_000
        val summary = SafeToSpendCalculator.calculate(
            transactions = txs,
            wallets = emptyList(),
            overallBudget = budget,
            bills = emptyList(),
            cycleRange = cycleRange,
            todayEpochDay = 109L
        )

        assertEquals(1, summary.remainingDaysInCycle)
        assertEquals(500_000L, summary.dailyAllowanceMinor)
        assertEquals(100_000L, summary.todaySpendMinor)
        assertEquals(DailySpendStatus.ON_TRACK, summary.status)
    }

    @Test
    fun `no budget falls back to liquid wallets excluding savings vault and credit cards`() {
        val wallets = listOf(
            WalletWithBalance(
                wallet = WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET, includeInSafeToSpend = true),
                currentBalanceMinor = 400_000L
            ),
            WalletWithBalance(
                wallet = WalletModel(id = 2L, name = "Vault", type = WalletType.SAVINGS_VAULT, includeInSafeToSpend = false),
                currentBalanceMinor = 1_000_000L
            ),
            WalletWithBalance(
                wallet = WalletModel(id = 3L, name = "CC", type = WalletType.CREDIT_CARD, includeInSafeToSpend = false),
                currentBalanceMinor = -150_000L
            )
        )
        val txs = listOf(tx(TransactionType.EXPENSE, 100_000L, 108L))
        // today = 108 -> remainingDays = 2
        // current liquid = 400_000; liquidBeforeToday = 400_000 + 100_000 = 500_000 -> daily = 250_000
        val summary = SafeToSpendCalculator.calculate(
            transactions = txs,
            wallets = wallets,
            overallBudget = null,
            bills = emptyList(),
            cycleRange = cycleRange,
            todayEpochDay = 108L
        )

        assertTrue(summary.isLiquidCashFallback)
        assertEquals(250_000L, summary.dailyAllowanceMinor)
        assertEquals(150_000L, summary.remainingTodayMinor)
        assertEquals(DailySpendStatus.ON_TRACK, summary.status)
    }

    @Test
    fun `overspending daily allowance triggers OVER_PACE and resets streak`() {
        val budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 500_000L)
        val txs = listOf(tx(TransactionType.EXPENSE, 200_000L, 109L))
        // Wait: limit 500_000 on 5 days remaining (day 105) -> allowance 100_000, spent 200_000
        val summary = SafeToSpendCalculator.calculate(
            transactions = txs.map { it.copy(epochDay = 105L) },
            wallets = emptyList(),
            overallBudget = budget,
            bills = emptyList(),
            cycleRange = cycleRange,
            todayEpochDay = 105L
        )

        assertEquals(DailySpendStatus.OVER_PACE, summary.status)
        assertEquals(100_000L, summary.overPaceMinor)
        assertEquals(0L, summary.remainingTodayMinor)
        assertEquals(0, summary.onBudgetStreakDays)
    }
}
