package com.improvement.moneytracker.feature.quickadd.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme

private fun previewQuickAddState(
    type: TransactionType = TransactionType.EXPENSE,
    expression: String = "145+50",
    splitEnabled: Boolean = false
): QuickAddUiState.Success = QuickAddUiState.Success(
    type = type,
    expression = expression,
    evaluatedAmountMinor = 19_500L,
    hasActiveOperator = expression.contains("+"),
    activeOperator = if (expression.contains("+")) '+' else null,
    wallets = listOf(
        WalletWithBalance(WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET), 540_000L),
        WalletWithBalance(WalletModel(id = 2L, name = "Maya", type = WalletType.E_WALLET), 320_000L),
        WalletWithBalance(WalletModel(id = 3L, name = "BPI Payroll", type = WalletType.BANK), 1_850_000L)
    ),
    selectedWalletId = 1L,
    selectedToWalletId = 2L,
    categories = listOf(
        CategoryModel(id = 1L, name = "Coffee & Merienda", type = CategoryType.EXPENSE),
        CategoryModel(id = 2L, name = "Groceries", type = CategoryType.EXPENSE),
        CategoryModel(id = 3L, name = "Transport & Commute", type = CategoryType.EXPENSE),
        CategoryModel(id = 4L, name = "Salary & Payroll", type = CategoryType.INCOME)
    ),
    selectedCategoryId = 1L,
    isSplit7030Enabled = splitEnabled,
    secondaryCategoryId = 2L,
    tags = listOf(
        TagModel(id = 1L, name = "Work"),
        TagModel(id = 2L, name = "Reimbursable")
    ),
    selectedTagIds = setOf(1L),
    merchant = "Pickup Coffee",
    note = "Iced Spanish Latte",
    epochDay = 20_423L
)

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "QuickAdd Light", showBackground = true)
@Composable
private fun QuickAddLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        QuickAddTransactionContent(
            uiState = previewQuickAddState(splitEnabled = true),
            onEvent = {},
            onDismiss = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "QuickAdd Dark", showBackground = true)
@Composable
private fun QuickAddDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        QuickAddTransactionContent(
            uiState = previewQuickAddState(type = TransactionType.TRANSFER, expression = "3000"),
            onEvent = {},
            onDismiss = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "QuickAdd Pink", showBackground = true)
@Composable
private fun QuickAddPinkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.PINK) {
        QuickAddTransactionContent(
            uiState = previewQuickAddState(),
            onEvent = {},
            onDismiss = {}
        )
    }
}
