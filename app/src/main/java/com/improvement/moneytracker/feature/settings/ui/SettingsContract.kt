package com.improvement.moneytracker.feature.settings.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.LedgerSlot
import com.improvement.moneytracker.core.model.ThemeMode

@Immutable
data class SettingsData(
    val themeMode: ThemeMode,
    val currencyCode: String,
    val budgetCycleStartDay: Int,
    val hideAmountsPrivacyMode: Boolean,
    val activeLedgerId: String,
    val ledgerSlots: List<LedgerSlot>,
    val billRemindersEnabled: Boolean,
    val overspendAlertsEnabled: Boolean,
    val dailyLogNudgeEnabled: Boolean,
    val categories: List<CategoryModel>,
    val isBackupBusy: Boolean,
    val statusMessage: String? = null
)

@Immutable
sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Success(val data: SettingsData) : SettingsUiState
    data class Error(val message: String) : SettingsUiState
}

sealed interface SettingsUiEvent {
    data class SelectTheme(val mode: ThemeMode) : SettingsUiEvent
    data class SelectCurrency(val currencyCode: String) : SettingsUiEvent
    data class SelectCycleStartDay(val day: Int) : SettingsUiEvent
    data class ToggleHideBalances(val hidden: Boolean) : SettingsUiEvent
    data class SwitchLedgerSlot(val ledgerId: String) : SettingsUiEvent
    data class ToggleBillReminders(val enabled: Boolean) : SettingsUiEvent
    data class ToggleOverspendAlerts(val enabled: Boolean) : SettingsUiEvent
    data class ToggleDailyLogNudge(val enabled: Boolean) : SettingsUiEvent
    data class AddCategory(
        val name: String,
        val type: CategoryType,
        val group: BudgetGroup,
        val colorHex: String
    ) : SettingsUiEvent
    data class SetCategoryArchived(val categoryId: Long, val archived: Boolean) : SettingsUiEvent
    data class ExportBackup(val destinationUriString: String) : SettingsUiEvent
    data class RestoreBackup(val sourceUriString: String) : SettingsUiEvent
    data class ExportCsv(val destinationUriString: String) : SettingsUiEvent
    data object ClearMessage : SettingsUiEvent
    data object Retry : SettingsUiEvent
}
