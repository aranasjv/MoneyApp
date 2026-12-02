package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import kotlin.math.max

object SafeToSpendCalculator {

    fun calculate(
        transactions: List<TransactionModel>,
        wallets: List<WalletWithBalance>,
        overallBudget: BudgetModel?,
        bills: List<BillWithComputedStatus>,
        cycleRange: LongRange,
        todayEpochDay: Long = CalendarUtils.todayEpochDay()
    ): SafeToSpendSummary {
        val remainingDays = CalendarUtils.remainingDaysInCycleInclusive(cycleRange, todayEpochDay)

        val cycleNetExpenses = transactions
            .asSequence()
            .filter { it.epochDay in cycleRange }
            .sumOf { txNetExpenseMinor(it) }
            .coerceAtLeast(0L)

        val todayNetSpend = transactions
            .asSequence()
            .filter { it.epochDay == todayEpochDay }
            .sumOf { txNetExpenseMinor(it) }
            .coerceAtLeast(0L)

        val spendBeforeToday = (cycleNetExpenses - todayNetSpend).coerceAtLeast(0L)

        val unpaidBillsMinor = bills
            .asSequence()
            .filter { it.bill.isActive && it.status != BillStatus.PAID && it.dueEpochDay <= cycleRange.last }
            .sumOf { it.bill.amountMinor.coerceAtLeast(0L) }

        val isFallback = overallBudget == null || overallBudget.limitMinor <= 0L

        val availableBeforeTodayMinor: Long
        val cycleRemainingMinor: Long

        if (!isFallback) {
            val budgetCap = overallBudget!!.limitMinor
            availableBeforeTodayMinor = (budgetCap - spendBeforeToday - unpaidBillsMinor).coerceAtLeast(0L)
            cycleRemainingMinor = (budgetCap - cycleNetExpenses - unpaidBillsMinor).coerceAtLeast(0L)
        } else {
            val currentLiquidMinor = wallets
                .asSequence()
                .filter { !it.wallet.isArchived && it.wallet.includeInSafeToSpend }
                .sumOf { it.currentBalanceMinor }
            val liquidBeforeToday = currentLiquidMinor + todayNetSpend
            availableBeforeTodayMinor = (liquidBeforeToday - unpaidBillsMinor).coerceAtLeast(0L)
            cycleRemainingMinor = (currentLiquidMinor - unpaidBillsMinor).coerceAtLeast(0L)
        }

        val dailyAllowanceMinor = max(0L, availableBeforeTodayMinor / remainingDays)
        val remainingTodayMinor = (dailyAllowanceMinor - todayNetSpend).coerceAtLeast(0L)
        val overPaceMinor = (todayNetSpend - dailyAllowanceMinor).coerceAtLeast(0L)

        val todayRatio = when {
            dailyAllowanceMinor <= 0L -> if (todayNetSpend > 0L) 1f else 0f
            else -> (todayNetSpend.toFloat() / dailyAllowanceMinor.toFloat()).coerceAtLeast(0f)
        }

        val status = evaluateDailyStatus(
            daySpendMinor = todayNetSpend,
            dailyAllowanceMinor = dailyAllowanceMinor,
            hasAnyTransactionsToday = transactions.any { it.epochDay == todayEpochDay }
        )

        val streak = calculateOnBudgetStreak(
            transactions = transactions,
            dailyAllowanceBaselineMinor = dailyAllowanceMinor,
            cycleRange = cycleRange,
            todayEpochDay = todayEpochDay
        )

        return SafeToSpendSummary(
            dailyAllowanceMinor = dailyAllowanceMinor,
            todaySpendMinor = todayNetSpend,
            remainingTodayMinor = remainingTodayMinor,
            overPaceMinor = overPaceMinor,
            todaySpendRatio = todayRatio,
            cycleBudgetRemainingMinor = cycleRemainingMinor,
            unpaidBillsDueInCycleMinor = unpaidBillsMinor,
            remainingDaysInCycle = remainingDays,
            status = status,
            isLiquidCashFallback = isFallback,
            onBudgetStreakDays = streak
        )
    }

    fun evaluateDailyStatus(
        daySpendMinor: Long,
        dailyAllowanceMinor: Long,
        hasAnyTransactionsToday: Boolean
    ): DailySpendStatus {
        return when {
            daySpendMinor <= 0L -> if (hasAnyTransactionsToday) DailySpendStatus.NO_SPEND else DailySpendStatus.NO_ACTIVITY
            dailyAllowanceMinor <= 0L -> DailySpendStatus.OVER_PACE
            daySpendMinor > dailyAllowanceMinor -> DailySpendStatus.OVER_PACE
            daySpendMinor >= (dailyAllowanceMinor * 80L) / 100L -> DailySpendStatus.NEAR_LIMIT
            else -> DailySpendStatus.ON_TRACK
        }
    }

    fun calculateOnBudgetStreak(
        transactions: List<TransactionModel>,
        dailyAllowanceBaselineMinor: Long,
        cycleRange: LongRange,
        todayEpochDay: Long
    ): Int {
        if (dailyAllowanceBaselineMinor <= 0L) return 0
        val netSpendByDay = transactions
            .asSequence()
            .filter { it.epochDay in cycleRange.first..todayEpochDay }
            .groupBy { it.epochDay }
            .mapValues { (_, list) -> list.sumOf { txNetExpenseMinor(it) }.coerceAtLeast(0L) }

        val todaySpend = netSpendByDay[todayEpochDay] ?: 0L
        if (todaySpend > dailyAllowanceBaselineMinor) return 0

        var streak = 0
        var cursor = todayEpochDay
        while (cursor >= cycleRange.first) {
            val spend = netSpendByDay[cursor] ?: 0L
            if (spend <= dailyAllowanceBaselineMinor) {
                streak++
                cursor--
            } else {
                break
            }
        }
        return streak
    }

    private fun txNetExpenseMinor(tx: TransactionModel): Long = when (tx.type) {
        TransactionType.EXPENSE -> tx.amountMinor
        TransactionType.REFUND -> -tx.amountMinor
        TransactionType.INCOME,
        TransactionType.TRANSFER,
        TransactionType.ADJUSTMENT -> 0L
    }
}
