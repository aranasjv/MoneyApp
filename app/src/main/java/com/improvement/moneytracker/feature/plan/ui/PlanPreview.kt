package com.improvement.moneytracker.feature.plan.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.SavingsGoalProgress
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme

private fun samplePlanSuccessState(segment: PlanSegment): PlanUiState.Success {
    val cash = WalletWithBalance(
        wallet = WalletModel(id = 1L, name = "Cash", type = WalletType.CASH, colorHex = "#64748B"),
        currentBalanceMinor = 250_000L
    )
    val gcash = WalletWithBalance(
        wallet = WalletModel(id = 2L, name = "GCash", type = WalletType.E_WALLET, colorHex = "#007DFE"),
        currentBalanceMinor = 540_000L
    )
    val bpi = WalletWithBalance(
        wallet = WalletModel(id = 3L, name = "BPI Payroll", type = WalletType.BANK, colorHex = "#B91C1C"),
        currentBalanceMinor = 1_850_000L
    )
    val vault = WalletWithBalance(
        wallet = WalletModel(
            id = 4L,
            name = "SeaBank Vault",
            type = WalletType.SAVINGS_VAULT,
            includeInSafeToSpend = false,
            colorHex = "#0D9488"
        ),
        currentBalanceMinor = 3_500_000L
    )
    val cc = WalletWithBalance(
        wallet = WalletModel(
            id = 5L,
            name = "BPI Rewards CC",
            type = WalletType.CREDIT_CARD,
            creditLimitMinor = 6_000_000L,
            statementDay = 12,
            dueDay = 28,
            includeInSafeToSpend = false,
            colorHex = "#7C3AED"
        ),
        currentBalanceMinor = -1_420_000L
    )

    val foodCat = CategoryModel(id = 10L, name = "Food & Dining", colorHex = "#006C51", budgetGroup = BudgetGroup.NEEDS)
    val coffeeCat = CategoryModel(id = 11L, name = "Coffee & Merienda", colorHex = "#D97706", budgetGroup = BudgetGroup.WANTS)
    val today = CalendarUtils.todayEpochDay()

    return PlanUiState.Success(
        selectedSegment = segment,
        currencyCode = "PHP",
        hideAmounts = false,
        netWorth = NetWorthSummary(
            assetsMinor = 6_140_000L,
            liabilitiesMinor = 1_420_000L,
            netWorthMinor = 4_720_000L,
            liquidCashMinor = 2_640_000L
        ),
        cashEWalletGroup = listOf(cash, gcash),
        bankVaultGroup = listOf(bpi, vault),
        creditCardGroup = listOf(cc),
        allWallets = listOf(cash, gcash, bpi, vault, cc),
        overallBudget = CategoryBudgetProgress(
            budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 3_000_000L),
            category = null,
            title = "Overall Monthly Budget",
            spentMinor = 1_650_000L,
            remainingMinor = 1_350_000L,
            progressRatio = 0.55f,
            isNearLimit = false,
            isOverBudget = false
        ),
        categoryBudgets = listOf(
            CategoryBudgetProgress(
                budget = BudgetModel(id = 2L, categoryId = 10L, cycleKey = "2026-12", limitMinor = 1_200_000L),
                category = foodCat,
                title = "Food & Dining",
                spentMinor = 980_000L,
                remainingMinor = 220_000L,
                progressRatio = 0.82f,
                isNearLimit = true,
                isOverBudget = false
            ),
            CategoryBudgetProgress(
                budget = BudgetModel(id = 3L, categoryId = 11L, cycleKey = "2026-12", limitMinor = 400_000L),
                category = coffeeCat,
                title = "Coffee & Merienda",
                spentMinor = 210_000L,
                remainingMinor = 190_000L,
                progressRatio = 0.52f,
                isNearLimit = false,
                isOverBudget = false
            )
        ),
        totalMonthlyBudgetLimitMinor = 3_000_000L,
        totalMonthlySpentMinor = 1_650_000L,
        monthlyIncomeMinor = 4_500_000L,
        bills = listOf(
            BillWithComputedStatus(
                bill = BillModel(id = 1L, name = "PLDT Fiber", amountMinor = 169_900L, dueDayOfMonth = 15, walletId = 2L, categoryId = 10L),
                status = BillStatus.DUE_SOON,
                dueEpochDay = today + 2,
                daysUntilDue = 2
            ),
            BillWithComputedStatus(
                bill = BillModel(id = 2L, name = "Meralco", amountMinor = 320_000L, dueDayOfMonth = 5, walletId = 3L, categoryId = 10L, lastPaidCycleKey = "2026-12"),
                status = BillStatus.PAID,
                dueEpochDay = today - 5,
                daysUntilDue = -5
            )
        ),
        goals = listOf(
            SavingsGoalProgress(
                goal = SavingsGoalModel(
                    id = 1L,
                    name = "Emergency Fund",
                    targetAmountMinor = 10_000_000L,
                    savedAmountMinor = 6_400_000L,
                    targetEpochDay = today + 180,
                    colorHex = "#0891B2"
                ),
                remainingMinor = 3_600_000L,
                progressRatio = 0.64f,
                monthlyPaceNeededMinor = 600_000L
            )
        ),
        totalEarmarkedSavingsMinor = 6_400_000L,
        totalGoalsTargetMinor = 10_000_000L,
        expenseCategories = listOf(foodCat, coffeeCat),
        safeToSpend = SafeToSpendSummary(
            dailyAllowanceMinor = 95_000L,
            todaySpendMinor = 24_500L,
            remainingTodayMinor = 70_500L,
            overPaceMinor = 0L,
            todaySpendRatio = 0.25f,
            cycleBudgetRemainingMinor = 1_350_000L,
            unpaidBillsDueInCycleMinor = 169_900L,
            remainingDaysInCycle = 14,
            status = DailySpendStatus.ON_TRACK,
            isLiquidCashFallback = false,
            onBudgetStreakDays = 5
        )
    )
}

@Preview(name = "Plan Loading", showBackground = true)
@Composable
private fun PlanLoadingPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlanScreen(uiState = PlanUiState.Loading, onEvent = {})
        }
    }
}

@Preview(name = "Plan Error", showBackground = true)
@Composable
private fun PlanErrorPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlanScreen(uiState = PlanUiState.Error("Failed to read wallets"), onEvent = {})
        }
    }
}

@Preview(name = "Plan Wallets Light", showBackground = true)
@Composable
private fun PlanWalletsLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlanScreen(uiState = samplePlanSuccessState(PlanSegment.WALLETS), onEvent = {})
        }
    }
}

@Preview(name = "Plan Budgets Dark", showBackground = true)
@Composable
private fun PlanBudgetsDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlanScreen(uiState = samplePlanSuccessState(PlanSegment.BUDGETS), onEvent = {})
        }
    }
}

@Preview(name = "Plan Goals Pink", showBackground = true)
@Composable
private fun PlanGoalsPinkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.PINK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlanScreen(uiState = samplePlanSuccessState(PlanSegment.GOALS), onEvent = {})
        }
    }
}
