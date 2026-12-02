package com.improvement.moneytracker.domain

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.GoalContributionModel
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType

@Immutable
data class WalletWithBalance(
    val wallet: WalletModel,
    val currentBalanceMinor: Long,
    val monthInflowMinor: Long = 0L,
    val monthOutflowMinor: Long = 0L
) {
    val liabilityOwedMinor: Long
        get() = if (wallet.type == WalletType.CREDIT_CARD && currentBalanceMinor < 0L) {
            -currentBalanceMinor
        } else {
            0L
        }

    val utilizationPct: Int
        get() {
            val limit = wallet.creditLimitMinor ?: return 0
            if (wallet.type != WalletType.CREDIT_CARD || limit <= 0L) return 0
            return ((liabilityOwedMinor * 100.0) / limit).toInt().coerceIn(0, 999)
        }
}

@Immutable
data class SafeToSpendSummary(
    val dailyAllowanceMinor: Long,
    val todaySpendMinor: Long,
    val remainingTodayMinor: Long,
    val overPaceMinor: Long,
    val todaySpendRatio: Float,
    val cycleBudgetRemainingMinor: Long,
    val unpaidBillsDueInCycleMinor: Long,
    val remainingDaysInCycle: Int,
    val status: DailySpendStatus,
    val isLiquidCashFallback: Boolean,
    val onBudgetStreakDays: Int
)

@Immutable
data class MonthlyCashflowSummary(
    val cycleKey: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val refundOffsetMinor: Long,
    val netCashflowMinor: Long,
    val transferVolumeMinor: Long,
    val savingsRatePct: Int
)

@Immutable
data class CategorySpendSummary(
    val category: CategoryModel?,
    val categoryId: Long?,
    val categoryName: String,
    val colorHex: String,
    val spentMinor: Long,
    val percentage: Float,
    val transactionCount: Int
)

@Immutable
data class CategoryBudgetProgress(
    val budget: BudgetModel,
    val category: CategoryModel?,
    val title: String,
    val spentMinor: Long,
    val remainingMinor: Long,
    val progressRatio: Float,
    val isNearLimit: Boolean,
    val isOverBudget: Boolean,
    val effectiveLimitMinor: Long = budget.limitMinor,
    val rolloverDeltaMinor: Long = 0L
)

@Immutable
data class BillWithComputedStatus(
    val bill: BillModel,
    val status: BillStatus,
    val dueEpochDay: Long,
    val daysUntilDue: Long
)

@Immutable
data class SavingsGoalProgress(
    val goal: SavingsGoalModel,
    val remainingMinor: Long,
    val progressRatio: Float,
    val monthlyPaceNeededMinor: Long?,
    val contributions: List<GoalContributionModel> = emptyList()
)

@Immutable
data class NetWorthSummary(
    val assetsMinor: Long,
    val liabilitiesMinor: Long,
    val netWorthMinor: Long,
    val liquidCashMinor: Long
)

@Immutable
data class DailyCalendarSpend(
    val epochDay: Long,
    val expenseMinor: Long,
    val incomeMinor: Long,
    val transactionCount: Int,
    val status: DailySpendStatus
)

@Immutable
data class MonthlyTrendPoint(
    val cycleKey: String,
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netWorthMinor: Long
)

@Immutable
data class MonthOverMonthComparison(
    val currentExpenseMinor: Long,
    val previousExpenseMinor: Long,
    val deltaMinor: Long,
    val deltaPct: Double?,
    val savingsRatePct: Int
)

@Immutable
data class AutoBudgetAllocationItem(
    val categoryId: Long,
    val categoryName: String,
    val budgetGroup: BudgetGroup,
    val suggestedLimitMinor: Long,
    val groupSharePct: Int
)

@Immutable
data class FinanceSuggestionItem(
    val title: String,
    val actionBadge: String,
    val detail: String
)

@Immutable
data class FinanceCoachInsight(
    val headline: String,
    val summary: String,
    val highlights: List<String>,
    val suggestions: List<FinanceSuggestionItem>,
    val source: AnalysisSource,
    val generatedAtMillis: Long = System.currentTimeMillis(),
    val errorNote: String? = null
)
