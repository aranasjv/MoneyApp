package com.improvement.moneytracker.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private data class SettingsDraft(
        val isBackupBusy: Boolean = false,
        val statusMessage: String? = null
    )

    private val retryTrigger = MutableStateFlow(0)
    private val draftFlow = MutableStateFlow(SettingsDraft())

    val uiState: StateFlow<SettingsUiState> = retryTrigger
        .flatMapLatest {
            combine(
                settingsRepository.settingsFlow,
                transactionRepository.observeAllCategories(),
                draftFlow
            ) { settings, categories, draft ->
                SettingsUiState.Success(
                    SettingsData(
                        themeMode = settings.themeMode,
                        currencyCode = settings.currencyCode,
                        budgetCycleStartDay = settings.budgetCycleStartDay,
                        hideAmountsPrivacyMode = settings.hideAmountsPrivacyMode,
                        activeLedgerId = settings.activeLedgerId,
                        ledgerSlots = MoneySettingsDataStore.AVAILABLE_LEDGER_SLOTS,
                        billRemindersEnabled = settings.billRemindersEnabled,
                        overspendAlertsEnabled = settings.overspendAlertsEnabled,
                        dailyLogNudgeEnabled = settings.dailyLogNudgeEnabled,
                        categories = categories,
                        isBackupBusy = draft.isBackupBusy,
                        statusMessage = draft.statusMessage
                    )
                ) as SettingsUiState
            }
                .flowOn(Dispatchers.Default)
                .catch { err ->
                    emit(SettingsUiState.Error(err.message ?: "Unable to load settings."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState.Loading
        )

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.SelectTheme -> viewModelScope.launch {
                settingsRepository.setThemeMode(event.mode)
            }

            is SettingsUiEvent.SelectCurrency -> viewModelScope.launch {
                settingsRepository.setCurrencyCode(event.currencyCode)
                draftFlow.update { it.copy(statusMessage = "Currency set to ${event.currencyCode}") }
            }

            is SettingsUiEvent.SelectCycleStartDay -> viewModelScope.launch {
                settingsRepository.setBudgetCycleStartDay(event.day)
                draftFlow.update { it.copy(statusMessage = "Cycle start set to day ${event.day}") }
            }

            is SettingsUiEvent.ToggleHideBalances -> viewModelScope.launch {
                settingsRepository.setHideAmountsPrivacyMode(event.hidden)
            }

            is SettingsUiEvent.SwitchLedgerSlot -> viewModelScope.launch {
                settingsRepository.setActiveLedgerId(event.ledgerId)
                val label = MoneySettingsDataStore.AVAILABLE_LEDGER_SLOTS
                    .firstOrNull { it.id == event.ledgerId }?.label ?: event.ledgerId
                draftFlow.update { it.copy(statusMessage = "Switched to $label ledger") }
            }

            is SettingsUiEvent.ToggleBillReminders -> viewModelScope.launch {
                settingsRepository.setBillRemindersEnabled(event.enabled)
            }

            is SettingsUiEvent.ToggleOverspendAlerts -> viewModelScope.launch {
                settingsRepository.setOverspendAlertsEnabled(event.enabled)
            }

            is SettingsUiEvent.ToggleDailyLogNudge -> viewModelScope.launch {
                settingsRepository.setDailyLogNudgeEnabled(event.enabled)
            }

            is SettingsUiEvent.AddCategory -> viewModelScope.launch {
                val cleanName = event.name.trim()
                if (cleanName.isEmpty()) {
                    draftFlow.update { it.copy(statusMessage = "Category name cannot be empty.") }
                    return@launch
                }
                val newCategory = CategoryModel(
                    name = cleanName,
                    type = event.type,
                    colorHex = event.colorHex,
                    budgetGroup = event.group,
                    isPreset = false,
                    isArchived = false,
                    sortOrder = 99
                )
                transactionRepository.upsertCategory(newCategory)
                draftFlow.update { it.copy(statusMessage = "Added category \"$cleanName\"") }
            }

            is SettingsUiEvent.SetCategoryArchived -> viewModelScope.launch {
                transactionRepository.archiveCategory(event.categoryId, event.archived)
                draftFlow.update {
                    it.copy(statusMessage = if (event.archived) "Category archived" else "Category restored")
                }
            }

            is SettingsUiEvent.ExportBackup -> viewModelScope.launch {
                draftFlow.update { it.copy(isBackupBusy = true) }
                val res = settingsRepository.exportBackup(event.destinationUriString)
                draftFlow.update {
                    it.copy(
                        isBackupBusy = false,
                        statusMessage = res.fold(
                            onSuccess = { msg -> msg },
                            onFailure = { err -> "Export failed: ${err.message ?: "unknown error"}" }
                        )
                    )
                }
            }

            is SettingsUiEvent.RestoreBackup -> viewModelScope.launch {
                draftFlow.update { it.copy(isBackupBusy = true) }
                val res = settingsRepository.restoreBackup(event.sourceUriString)
                draftFlow.update {
                    it.copy(
                        isBackupBusy = false,
                        statusMessage = res.fold(
                            onSuccess = { msg -> msg },
                            onFailure = { err -> "Restore failed: ${err.message ?: "invalid backup"}" }
                        )
                    )
                }
            }

            is SettingsUiEvent.ExportCsv -> viewModelScope.launch {
                draftFlow.update { it.copy(isBackupBusy = true) }
                val res = settingsRepository.exportCsv(event.destinationUriString)
                draftFlow.update {
                    it.copy(
                        isBackupBusy = false,
                        statusMessage = res.fold(
                            onSuccess = { msg -> msg },
                            onFailure = { err -> "CSV export failed: ${err.message ?: "unknown error"}" }
                        )
                    )
                }
            }

            SettingsUiEvent.ClearMessage -> draftFlow.update { it.copy(statusMessage = null) }

            SettingsUiEvent.Retry -> {
                retryTrigger.value += 1
            }
        }
    }
}
