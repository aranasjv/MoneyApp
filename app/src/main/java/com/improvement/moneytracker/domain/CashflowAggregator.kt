package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

object CashflowAggregator {

    fun summarizeCycle(
        cycleKey: String,
        transactions: List<TransactionModel>,
        cycleRange: LongRange
    ): MonthlyCashflowSummary {
        var incomeMinor = 0L
        var grossExpenseMinor = 0L
        var refundOffsetMinor = 0L
        var transferVolumeMinor = 0L

        for (tx in transactions) {
            if (tx.epochDay !in cycleRange) continue
            when (tx.type) {
                TransactionType.INCOME -> incomeMinor += tx.amountMinor
                TransactionType.EXPENSE -> grossExpenseMinor += tx.amountMinor
                TransactionType.REFUND -> refundOffsetMinor += tx.amountMinor
                TransactionType.TRANSFER -> transferVolumeMinor += tx.amountMinor
                TransactionType.ADJUSTMENT -> Unit
            }
        }

        val netExpenseMinor = (grossExpenseMinor - refundOffsetMinor).coerceAtLeast(0L)
        val netCashflowMinor = incomeMinor - netExpenseMinor
        val savingsRatePct = if (incomeMinor > 0L) {
            (((incomeMinor - netExpenseMinor) * 100.0) / incomeMinor).toInt().coerceIn(-999, 100)
        } else {
            0
        }

        return MonthlyCashflowSummary(
            cycleKey = cycleKey,
            incomeMinor = incomeMinor,
            expenseMinor = netExpenseMinor,
            refundOffsetMinor = refundOffsetMinor,
            netCashflowMinor = netCashflowMinor,
            transferVolumeMinor = transferVolumeMinor,
            savingsRatePct = savingsRatePct
        )
    }

    fun categorySpendMap(
        transactions: List<TransactionModel>,
        dateRange: LongRange
    ): Map<Long?, Long> {
        val totals = LinkedHashMap<Long?, Long>()
        for (tx in transactions) {
            if (tx.epochDay !in dateRange) continue
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    if (tx.splits.isNotEmpty()) {
                        for (split in tx.splits) {
                            totals[split.categoryId] = (totals[split.categoryId] ?: 0L) + split.amountMinor
                        }
                    } else {
                        totals[tx.categoryId] = (totals[tx.categoryId] ?: 0L) + tx.amountMinor
                    }
                }
                TransactionType.REFUND -> {
                    totals[tx.categoryId] = (totals[tx.categoryId] ?: 0L) - tx.amountMinor
                }
                TransactionType.INCOME,
                TransactionType.TRANSFER,
                TransactionType.ADJUSTMENT -> Unit
            }
        }
        return totals.mapValues { (_, v) -> v.coerceAtLeast(0L) }
    }

    fun categoryBreakdown(
        transactions: List<TransactionModel>,
        categories: List<CategoryModel>,
        dateRange: LongRange
    ): List<CategorySpendSummary> {
        val catById = categories.associateBy { it.id }
        val spendByCat = categorySpendMap(transactions, dateRange)
        val countsByCat = HashMap<Long?, Int>()

        for (tx in transactions) {
            if (tx.epochDay !in dateRange || tx.type != TransactionType.EXPENSE) continue
            if (tx.splits.isNotEmpty()) {
                tx.splits.map { it.categoryId }.distinct().forEach { cid ->
                    countsByCat[cid] = (countsByCat[cid] ?: 0) + 1
                }
            } else {
                countsByCat[tx.categoryId] = (countsByCat[tx.categoryId] ?: 0) + 1
            }
        }

        val totalSpend = spendByCat.values.sum().coerceAtLeast(1L)
        return spendByCat.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .map { (catId, spent) ->
                val cat = catId?.let { catById[it] }
                CategorySpendSummary(
                    category = cat,
                    categoryId = catId,
                    categoryName = cat?.name ?: "Uncategorized",
                    colorHex = cat?.colorHex ?: "#64748B",
                    spentMinor = spent,
                    percentage = (spent.toFloat() / totalSpend.toFloat()).coerceIn(0f, 1f),
                    transactionCount = countsByCat[catId] ?: 0
                )
            }
    }

    fun computeBudgetProgress(
        budgets: List<BudgetModel>,
        categories: List<CategoryModel>,
        transactions: List<TransactionModel>,
        cycleRange: LongRange,
        previousCycleBudgets: List<BudgetModel> = emptyList(),
        previousCycleRange: LongRange? = null
    ): List<CategoryBudgetProgress> {
        val catById = categories.associateBy { it.id }
        val spendByCat = categorySpendMap(transactions, cycleRange)
        val totalCycleSpend = summarizeCycle("", transactions, cycleRange).expenseMinor

        val prevBudgetsByCat = previousCycleBudgets.associateBy { it.categoryId }
        val prevSpendByCat = previousCycleRange?.let { categorySpendMap(transactions, it) }.orEmpty()
        val prevTotalSpend = previousCycleRange?.let { summarizeCycle("", transactions, it).expenseMinor } ?: 0L

        return budgets.map { budget ->
            val cat = budget.categoryId?.let { catById[it] }
            val spent = if (budget.categoryId == null) {
                totalCycleSpend
            } else {
                spendByCat[budget.categoryId] ?: 0L
            }

            val rolloverDelta = if (budget.rolloverEnabled && previousCycleRange != null) {
                val prevBudget = prevBudgetsByCat[budget.categoryId]
                if (prevBudget != null) {
                    val prevSpent = if (budget.categoryId == null) {
                        prevTotalSpend
                    } else {
                        prevSpendByCat[budget.categoryId] ?: 0L
                    }
                    prevBudget.limitMinor - prevSpent
                } else {
                    0L
                }
            } else {
                0L
            }

            val effectiveLimit = (budget.limitMinor + rolloverDelta).coerceAtLeast(0L)
            val remaining = (effectiveLimit - spent).coerceAtLeast(0L)
            val ratio = if (effectiveLimit > 0L) {
                (spent.toFloat() / effectiveLimit.toFloat()).coerceAtLeast(0f)
            } else if (spent > 0L) {
                1f
            } else {
                0f
            }
            val pct = if (effectiveLimit > 0L) ((spent * 100.0) / effectiveLimit).toInt() else if (spent > 0L) 100 else 0
            CategoryBudgetProgress(
                budget = budget,
                category = cat,
                title = cat?.name ?: "Overall Monthly Budget",
                spentMinor = spent,
                remainingMinor = remaining,
                progressRatio = ratio,
                isNearLimit = pct >= budget.alertThresholdPct && spent <= effectiveLimit,
                isOverBudget = spent > effectiveLimit,
                effectiveLimitMinor = effectiveLimit,
                rolloverDeltaMinor = rolloverDelta
            )
        }
    }

    fun monthOverMonthComparison(
        transactions: List<TransactionModel>,
        currentCycleKey: String,
        cycleStartDay: Int,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): MonthOverMonthComparison {
        val currentRange = CalendarUtils.cycleDateRange(currentCycleKey, cycleStartDay, payCycleMode)
        val prevKey = CalendarUtils.previousCycleKey(currentCycleKey, payCycleMode)
        val prevRange = CalendarUtils.cycleDateRange(prevKey, cycleStartDay, payCycleMode)

        val currentSummary = summarizeCycle(currentCycleKey, transactions, currentRange)
        val prevSummary = summarizeCycle(prevKey, transactions, prevRange)
        val delta = currentSummary.expenseMinor - prevSummary.expenseMinor
        val pct = if (prevSummary.expenseMinor > 0L) {
            (delta.toDouble() * 100.0) / prevSummary.expenseMinor.toDouble()
        } else {
            null
        }
        return MonthOverMonthComparison(
            currentExpenseMinor = currentSummary.expenseMinor,
            previousExpenseMinor = prevSummary.expenseMinor,
            deltaMinor = delta,
            deltaPct = pct,
            savingsRatePct = currentSummary.savingsRatePct
        )
    }

    fun buildDailyCalendarSpends(
        month: YearMonth,
        transactions: List<TransactionModel>,
        dailyAllowanceMinor: Long
    ): Map<Long, DailyCalendarSpend> {
        val range = CalendarUtils.monthEpochDayRange(month)
        val byDay = transactions.filter { it.epochDay in range }.groupBy { it.epochDay }
        val result = LinkedHashMap<Long, DailyCalendarSpend>()

        for (day in range) {
            val dayTxs = byDay[day].orEmpty()
            var grossExpense = 0L
            var refund = 0L
            var income = 0L
            for (tx in dayTxs) {
                when (tx.type) {
                    TransactionType.EXPENSE -> grossExpense += tx.amountMinor
                    TransactionType.REFUND -> refund += tx.amountMinor
                    TransactionType.INCOME -> income += tx.amountMinor
                    TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> Unit
                }
            }
            val netExpense = (grossExpense - refund).coerceAtLeast(0L)
            val status = SafeToSpendCalculator.evaluateDailyStatus(
                daySpendMinor = netExpense,
                dailyAllowanceMinor = dailyAllowanceMinor,
                hasAnyTransactionsToday = dayTxs.isNotEmpty()
            )
            result[day] = DailyCalendarSpend(
                epochDay = day,
                expenseMinor = netExpense,
                incomeMinor = income,
                transactionCount = dayTxs.size,
                status = if (dayTxs.isEmpty()) DailySpendStatus.NO_ACTIVITY else status
            )
        }
        return result
    }

    fun buildMonthlyTrends(
        transactions: List<TransactionModel>,
        wallets: List<WalletWithBalance>,
        currentCycleKey: String,
        cycleStartDay: Int,
        monthCount: Int = 6,
        payCycleMode: PayCycleMode = PayCycleMode.MONTHLY
    ): List<MonthlyTrendPoint> {
        val safeCount = monthCount.coerceIn(1, 12)
        val keys = ArrayList<String>(safeCount)
        var cursor = currentCycleKey
        repeat(safeCount) {
            keys.add(cursor)
            cursor = CalendarUtils.previousCycleKey(cursor, payCycleMode)
        }
        keys.reverse()

        val currentNetWorth = NetWorthCalculator.calculate(wallets).netWorthMinor
        val cycleCashflows = keys.map { key ->
            val range = CalendarUtils.cycleDateRange(key, cycleStartDay, payCycleMode)
            summarizeCycle(key, transactions, range)
        }

        val netWorthByIndex = LongArray(cycleCashflows.size)
        if (cycleCashflows.isNotEmpty()) {
            netWorthByIndex[cycleCashflows.lastIndex] = currentNetWorth
            for (i in cycleCashflows.lastIndex - 1 downTo 0) {
                netWorthByIndex[i] = netWorthByIndex[i + 1] - cycleCashflows[i + 1].netCashflowMinor
            }
        }

        return cycleCashflows.mapIndexed { idx, summary ->
            val baseKey = summary.cycleKey.substringBeforeLast("-", missingDelimiterValue = summary.cycleKey)
            val ym = runCatching { YearMonth.parse(baseKey) }.getOrElse { YearMonth.now() }
            val monthShort = ym.month.getDisplayName(TextStyle.SHORT, Locale.US)
            val label = when {
                summary.cycleKey.endsWith("-A") -> "$monthShort 1-15"
                summary.cycleKey.endsWith("-B") -> "$monthShort 16+"
                else -> monthShort
            }
            MonthlyTrendPoint(
                cycleKey = summary.cycleKey,
                label = label,
                incomeMinor = summary.incomeMinor,
                expenseMinor = summary.expenseMinor,
                netWorthMinor = netWorthByIndex[idx]
            )
        }
    }
}
