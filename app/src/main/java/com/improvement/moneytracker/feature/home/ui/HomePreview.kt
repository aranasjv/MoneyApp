package com.improvement.moneytracker.feature.home.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.FinanceSuggestionItem
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.ledger.ui.TransactionItemUi
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme

private fun previewHomeSuccessState(
    themeMode: ThemeMode = ThemeMode.LIGHT
): HomeUiState.Success = HomeUiState.Success(
    HomeData(
        greetingTitle = "Good morning",
        dateSubtitle = "Tue, Dec 1",
        activeLedgerLabel = "Personal",
        themeMode = themeMode,
        currencyCode = "PHP",
        privacyMasked = false,
        safeToSpend = SafeToSpendSummary(
            dailyAllowanceMinor = 85_000L,
            todaySpendMinor = 36_500L,
            remainingTodayMinor = 48_500L,
            overPaceMinor = 0L,
            todaySpendRatio = 0.43f,
            cycleBudgetRemainingMinor = 1_450_000L,
            unpaidBillsDueInCycleMinor = 287_000L,
            remainingDaysInCycle = 17,
            status = DailySpendStatus.ON_TRACK,
            isLiquidCashFallback = false,
            onBudgetStreakDays = 6
        ),
        monthlyCashflow = MonthlyCashflowSummary(
            cycleKey = "2026-12",
            incomeMinor = 2_800_000L,
            expenseMinor = 411_500L,
            refundOffsetMinor = 0L,
            netCashflowMinor = 2_388_500L,
            transferVolumeMinor = 300_000L,
            savingsRatePct = 85
        ),
        priorityBill = BillWithComputedStatus(
            bill = BillModel(
                id = 1L,
                name = "Meralco Electricity",
                amountMinor = 245_000L,
                dueDayOfMonth = 3,
                walletId = 2L,
                categoryId = 4L
            ),
            status = BillStatus.DUE_SOON,
            dueEpochDay = 20_425L,
            daysUntilDue = 2L
        ),
        coachInsight = FinanceCoachInsight(
            headline = "6-day on-budget streak!",
            summary = "You have ₱485 left in today's Safe-to-Spend pace.",
            highlights = listOf("Savings rate is 85% this cycle"),
            suggestions = listOf(FinanceSuggestionItem("Stay on track", "Tip", "Skip impulse delivery")),
            source = AnalysisSource.LOCAL
        ),
        wallets = listOf(
            WalletWithBalance(
                wallet = WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET, colorHex = "#007DFE"),
                currentBalanceMinor = 540_000L
            ),
            WalletWithBalance(
                wallet = WalletModel(id = 2L, name = "Maya", type = WalletType.E_WALLET, colorHex = "#00B14F"),
                currentBalanceMinor = 320_000L
            ),
            WalletWithBalance(
                wallet = WalletModel(id = 3L, name = "BPI Rewards CC", type = WalletType.CREDIT_CARD, creditLimitMinor = 6_000_000L, colorHex = "#7C3AED"),
                currentBalanceMinor = -225_000L
            )
        ),
        recentTransactions = listOf(
            TransactionItemUi(
                transaction = TransactionModel(
                    id = 1L,
                    type = TransactionType.EXPENSE,
                    amountMinor = 22_000L,
                    walletId = 1L,
                    epochDay = 20_423L,
                    timestampMillis = 1_764_561_600_000L,
                    merchant = "Jollibee"
                ),
                title = "Jollibee",
                subtitle = "Cash • Food & Dining",
                categoryName = "Food & Dining",
                categoryColorHex = "#E11D48",
                categoryIconKey = "restaurant",
                walletName = "Cash"
            ),
            TransactionItemUi(
                transaction = TransactionModel(
                    id = 2L,
                    type = TransactionType.EXPENSE,
                    amountMinor = 14_500L,
                    walletId = 2L,
                    epochDay = 20_423L,
                    timestampMillis = 1_764_554_400_000L,
                    merchant = "Pickup Coffee"
                ),
                title = "Pickup Coffee",
                subtitle = "Maya • Coffee & Merienda",
                categoryName = "Coffee & Merienda",
                categoryColorHex = "#9333EA",
                categoryIconKey = "local_cafe",
                walletName = "Maya"
            )
        )
    )
)

@Preview(name = "Home Light", showBackground = true)
@Composable
private fun HomeLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(
            uiState = previewHomeSuccessState(ThemeMode.LIGHT),
            onEvent = {}
        )
    }
}

@Preview(name = "Home Dark", showBackground = true)
@Composable
private fun HomeDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        HomeScreen(
            uiState = previewHomeSuccessState(ThemeMode.DARK),
            onEvent = {}
        )
    }
}

@Preview(name = "Home Pink", showBackground = true)
@Composable
private fun HomePinkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.PINK) {
        HomeScreen(
            uiState = previewHomeSuccessState(ThemeMode.PINK),
            onEvent = {}
        )
    }
}

@Preview(name = "Home Loading", showBackground = true)
@Composable
private fun HomeLoadingPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(
            uiState = HomeUiState.Loading,
            onEvent = {}
        )
    }
}
