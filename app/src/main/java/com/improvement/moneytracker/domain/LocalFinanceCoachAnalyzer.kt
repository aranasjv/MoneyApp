package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.DailySpendStatus

object LocalFinanceCoachAnalyzer {

    fun analyze(
        safeToSpend: SafeToSpendSummary,
        cashflow: MonthlyCashflowSummary,
        momComparison: MonthOverMonthComparison,
        categoryBreakdown: List<CategorySpendSummary>,
        budgetProgress: List<CategoryBudgetProgress>,
        bills: List<BillWithComputedStatus>,
        netWorth: NetWorthSummary,
        currencySymbol: String = "₱",
        errorNote: String? = null
    ): FinanceCoachInsight {
        val overBudget = budgetProgress.filter { it.isOverBudget && it.budget.categoryId != null }
        val nearLimit = budgetProgress.filter { it.isNearLimit && it.budget.categoryId != null }
        val dueBills = bills.filter {
            it.bill.isActive && (it.status == BillStatus.DUE_SOON || it.status == BillStatus.OVERDUE)
        }
        val topCategory = categoryBreakdown.firstOrNull()

        val headline = when {
            overBudget.isNotEmpty() ->
                "${overBudget.first().title} exceeded monthly cap"
            dueBills.any { it.status == BillStatus.OVERDUE } ->
                "Overdue bill needs attention"
            safeToSpend.status == DailySpendStatus.OVER_PACE ->
                "Daily spend pace is above target"
            cashflow.savingsRatePct >= 20 ->
                "Healthy ${cashflow.savingsRatePct}% savings pace this cycle"
            else ->
                "Smart Local Finance Summary"
        }

        val summary = buildString {
            append("You have $currencySymbol${formatWhole(safeToSpend.dailyAllowanceMinor)}/day safe to spend across ")
            append("${safeToSpend.remainingDaysInCycle} remaining day(s) in this cycle. ")
            if (topCategory != null) {
                append("${topCategory.categoryName} leads spending at ${(topCategory.percentage * 100).toInt()}% of outflows.")
            } else {
                append("Log your expenses to unlock category pacing and bill coverage tips.")
            }
        }

        val highlights = buildList {
            if (cashflow.incomeMinor > 0L) {
                add("Savings rate: ${cashflow.savingsRatePct}%")
            }
            momComparison.deltaPct?.let { pct ->
                val prefix = if (pct > 0) "+" else ""
                add("Spending vs last cycle: $prefix${pct.toInt()}%")
            }
            if (dueBills.isNotEmpty()) {
                val totalDue = dueBills.sumOf { it.bill.amountMinor }
                add("${dueBills.size} bill(s) due ($currencySymbol${formatWhole(totalDue)})")
            }
            if (netWorth.liquidCashMinor > 0L) {
                add("Liquid cash: $currencySymbol${formatWhole(netWorth.liquidCashMinor)}")
            }
        }.take(4)

        val suggestions = buildList {
            overBudget.take(2).forEach { item ->
                val overAmt = (item.spentMinor - item.budget.limitMinor).coerceAtLeast(0L)
                add(
                    FinanceSuggestionItem(
                        title = item.title,
                        actionBadge = "+$currencySymbol${formatWhole(overAmt)} over",
                        detail = "Pause non-essential ${item.title} spending for the next ${safeToSpend.remainingDaysInCycle.coerceAtMost(7)} days to rebalance."
                    )
                )
            }
            nearLimit.take(2).forEach { item ->
                add(
                    FinanceSuggestionItem(
                        title = item.title,
                        actionBadge = "${(item.progressRatio * 100).toInt()}% used",
                        detail = "$currencySymbol${formatWhole(item.remainingMinor)} remaining before hitting your ${item.title} cap."
                    )
                )
            }
            dueBills.take(2).forEach { item ->
                val badge = if (item.status == BillStatus.OVERDUE) "Overdue" else "Due in ${item.daysUntilDue}d"
                add(
                    FinanceSuggestionItem(
                        title = item.bill.name,
                        actionBadge = badge,
                        detail = "Reserve $currencySymbol${formatWhole(item.bill.amountMinor)} so Safe-to-Spend stays accurate."
                    )
                )
            }
            if (isEmpty()) {
                add(
                    FinanceSuggestionItem(
                        title = "On-Budget Streak (${safeToSpend.onBudgetStreakDays}d)",
                        actionBadge = "On Track",
                        detail = "Keep daily spending at or under $currencySymbol${formatWhole(safeToSpend.dailyAllowanceMinor)} to grow your savings reserve."
                    )
                )
            }
        }.take(4)

        return FinanceCoachInsight(
            headline = headline,
            summary = summary,
            highlights = highlights,
            suggestions = suggestions,
            source = AnalysisSource.LOCAL,
            errorNote = errorNote
        )
    }

    private fun formatWhole(minor: Long): String {
        val whole = kotlin.math.abs(minor) / 100L
        return "%,d".format(whole)
    }
}
