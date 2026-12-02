package com.improvement.moneytracker.feature.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.HOUSEHOLD_LEDGER_ID
import com.improvement.moneytracker.core.model.LedgerSlot
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme

private val sampleSettingsData = SettingsData(
    themeMode = ThemeMode.LIGHT,
    currencyCode = "PHP",
    budgetCycleStartDay = 1,
    payCycleMode = PayCycleMode.MONTHLY,
    hideAmountsPrivacyMode = false,
    activeLedgerId = DEFAULT_LEDGER_ID,
    ledgerSlots = listOf(
        LedgerSlot(DEFAULT_LEDGER_ID, "Personal"),
        LedgerSlot(HOUSEHOLD_LEDGER_ID, "Household")
    ),
    billRemindersEnabled = true,
    overspendAlertsEnabled = true,
    dailyLogNudgeEnabled = false,
    biometricLockEnabled = false,
    hasPin = true,
    aiProvider = AiProvider.HYBRID,
    geminiModel = "gemini-2.5-flash",
    geminiApiKeyInput = "",
    hasGeminiApiKey = false,
    deepseekModel = "deepseek-chat",
    deepseekApiKeyInput = "",
    hasDeepseekApiKey = false,
    isTestingConnection = false,
    connectionTestMessage = null,
    connectionTestSuccess = null,
    categories = listOf(
        CategoryModel(id = 1L, name = "Food & Dining", type = CategoryType.EXPENSE, colorHex = "#E11D48", budgetGroup = BudgetGroup.WANTS),
        CategoryModel(id = 2L, name = "Groceries", type = CategoryType.EXPENSE, colorHex = "#006C51", budgetGroup = BudgetGroup.NEEDS),
        CategoryModel(id = 3L, name = "Payroll", type = CategoryType.INCOME, colorHex = "#15803D", budgetGroup = BudgetGroup.SAVINGS)
    ),
    isBackupBusy = false
)

@Preview(name = "Settings Light", showBackground = true)
@Composable
private fun SettingsSheetLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Box(modifier = Modifier.padding(16.dp)) {
                SettingsSheetContent(
                    uiState = SettingsUiState.Success(sampleSettingsData),
                    onEvent = {},
                    onOpenCategoriesManager = {},
                    onOpenRecurringRules = {},
                    onRequestExportBackup = {},
                    onRequestRestoreBackup = {},
                    onRequestExportCsv = {}
                )
            }
        }
    }
}

@Preview(name = "Settings Dark", showBackground = true)
@Composable
private fun SettingsSheetDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Box(modifier = Modifier.padding(16.dp)) {
                SettingsSheetContent(
                    uiState = SettingsUiState.Success(sampleSettingsData.copy(themeMode = ThemeMode.DARK)),
                    onEvent = {},
                    onOpenCategoriesManager = {},
                    onOpenRecurringRules = {},
                    onRequestExportBackup = {},
                    onRequestRestoreBackup = {},
                    onRequestExportCsv = {}
                )
            }
        }
    }
}

@Preview(name = "Settings Error", showBackground = true)
@Composable
private fun SettingsSheetErrorPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Box(modifier = Modifier.padding(16.dp)) {
                SettingsSheetContent(
                    uiState = SettingsUiState.Error("DataStore read interrupted."),
                    onEvent = {},
                    onOpenCategoriesManager = {},
                    onOpenRecurringRules = {},
                    onRequestExportBackup = {},
                    onRequestRestoreBackup = {},
                    onRequestExportCsv = {}
                )
            }
        }
    }
}
