package com.improvement.moneytracker.feature.ledger.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import java.time.YearMonth

private fun previewLedgerSuccessState(): LedgerUiState.Success = LedgerUiState.Success(
    selectedMonth = YearMonth.of(2026, 12),
    monthLabel = "Dec 2026",
    availableTags = listOf(
        TagModel(id = 1L, name = "Work"),
        TagModel(id = 2L, name = "Reimbursable")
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
    dayGroups = listOf(
        LedgerDayGroup(
            epochDay = 20_423L,
            headerLabel = "TODAY • DEC 1",
            dailyNetMinor = -36_500L,
            items = listOf(
                TransactionItemUi(
                    transaction = TransactionModel(
                        id = 1L,
                        type = TransactionType.EXPENSE,
                        amountMinor = 22_000L,
                        walletId = 1L,
                        categoryId = 1L,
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
                        categoryId = 7L,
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
    ),
    totalMatchingCount = 2
)

@Preview(name = "Ledger Light", showBackground = true)
@Composable
private fun LedgerLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        LedgerScreen(
            uiState = previewLedgerSuccessState(),
            onEvent = {}
        )
    }
}

@Preview(name = "Ledger Dark", showBackground = true)
@Composable
private fun LedgerDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        LedgerScreen(
            uiState = previewLedgerSuccessState(),
            onEvent = {}
        )
    }
}

@Preview(name = "Ledger Pink", showBackground = true)
@Composable
private fun LedgerPinkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.PINK) {
        LedgerScreen(
            uiState = previewLedgerSuccessState(),
            onEvent = {}
        )
    }
}

@Preview(name = "Ledger Loading", showBackground = true)
@Composable
private fun LedgerLoadingPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        LedgerScreen(
            uiState = LedgerUiState.Loading,
            onEvent = {}
        )
    }
}
