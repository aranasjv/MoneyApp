package com.improvement.moneytracker.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AiProvider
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
        val hasPin: Boolean = false,
        val geminiKeyInput: String = "",
        val hasGeminiKey: Boolean = false,
        val deepseekKeyInput: String = "",
        val hasDeepseekKey: Boolean = false,
        val isTestingConnection: Boolean = false,
        val connectionTestMessage: String? = null,
        val connectionTestSuccess: Boolean? = null,
        val isBackupBusy: Boolean = false,
        val statusMessage: String? = null
    )

    private val retryTrigger = MutableStateFlow(0)
    private val draftFlow = MutableStateFlow(SettingsDraft())

    @Volatile
    private var latestSettings: MoneySettingsSnapshot = MoneySettingsSnapshot()

    val uiState: StateFlow<SettingsUiState> = retryTrigger
        .flatMapLatest {
            combine(
                settingsRepository.settingsFlow,
                transactionRepository.observeAllCategories(),
                draftFlow
            ) { settings, categories, draft ->
                latestSettings = settings
                SettingsUiState.Success(
                    SettingsData(
                        themeMode = settings.themeMode,
                        currencyCode = settings.currencyCode,
                        budgetCycleStartDay = settings.budgetCycleStartDay,
                        payCycleMode = settings.payCycleMode,
                        hideAmountsPrivacyMode = settings.hideAmountsPrivacyMode,
                        activeLedgerId = settings.activeLedgerId,
                        ledgerSlots = MoneySettingsDataStore.AVAILABLE_LEDGER_SLOTS,
                        billRemindersEnabled = settings.billRemindersEnabled,
                        overspendAlertsEnabled = settings.overspendAlertsEnabled,
                        dailyLogNudgeEnabled = settings.dailyLogNudgeEnabled,
                        biometricLockEnabled = settings.biometricLockEnabled,
                        hasPin = draft.hasPin,
                        aiProvider = settings.aiProvider,
                        geminiModel = settings.geminiModel,
                        geminiApiKeyInput = draft.geminiKeyInput,
                        hasGeminiApiKey = draft.hasGeminiKey,
                        deepseekModel = settings.deepseekModel,
                        deepseekApiKeyInput = draft.deepseekKeyInput,
                        hasDeepseekApiKey = draft.hasDeepseekKey,
                        isTestingConnection = draft.isTestingConnection,
                        connectionTestMessage = draft.connectionTestMessage,
                        connectionTestSuccess = draft.connectionTestSuccess,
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

    init {
        loadSecureSettings()
    }

    private fun loadSecureSettings() {
        viewModelScope.launch {
            val gemini = runCatching { settingsRepository.getGeminiApiKey() }.getOrDefault("")
            val deepseek = runCatching { settingsRepository.getDeepseekApiKey() }.getOrDefault("")
            val hasPin = runCatching { settingsRepository.hasPin() }.getOrDefault(false)
            draftFlow.update {
                it.copy(
                    hasPin = hasPin,
                    geminiKeyInput = gemini,
                    hasGeminiKey = gemini.isNotBlank(),
                    deepseekKeyInput = deepseek,
                    hasDeepseekKey = deepseek.isNotBlank()
                )
            }
        }
    }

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

            is SettingsUiEvent.SelectPayCycleMode -> viewModelScope.launch {
                settingsRepository.setPayCycleMode(event.mode)
                draftFlow.update { it.copy(statusMessage = "Pay cycle: ${event.mode.label}") }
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

            is SettingsUiEvent.ToggleBiometricLock -> viewModelScope.launch {
                settingsRepository.setBiometricLockEnabled(event.enabled)
                draftFlow.update {
                    it.copy(
                        statusMessage = if (event.enabled) {
                            "App Lock enabled"
                        } else {
                            "App Lock disabled"
                        }
                    )
                }
            }

            is SettingsUiEvent.SavePin -> viewModelScope.launch {
                val cleanPin = event.pin.filter { it.isDigit() }
                if (cleanPin.length != 4) {
                    draftFlow.update { it.copy(statusMessage = "PIN must be exactly 4 digits.") }
                    return@launch
                }
                settingsRepository.savePin(cleanPin)
                draftFlow.update {
                    it.copy(
                        hasPin = true,
                        statusMessage = "4-digit PIN encrypted & saved"
                    )
                }
            }

            SettingsUiEvent.ClearPin -> viewModelScope.launch {
                settingsRepository.clearPin()
                draftFlow.update {
                    it.copy(
                        hasPin = false,
                        statusMessage = "App Lock PIN cleared"
                    )
                }
            }

            is SettingsUiEvent.SelectAiProvider -> viewModelScope.launch {
                settingsRepository.setAiProvider(event.provider)
                draftFlow.update { it.copy(connectionTestMessage = null, connectionTestSuccess = null) }
            }

            is SettingsUiEvent.UpdateGeminiKeyInput -> {
                draftFlow.update { it.copy(geminiKeyInput = event.value) }
            }

            is SettingsUiEvent.SelectGeminiModel -> viewModelScope.launch {
                settingsRepository.setGeminiSettings(draftFlow.value.geminiKeyInput, event.model)
            }

            SettingsUiEvent.SaveGeminiKey -> viewModelScope.launch {
                val key = draftFlow.value.geminiKeyInput.trim()
                val model = latestSettings.geminiModel
                settingsRepository.setGeminiSettings(key, model)
                draftFlow.update {
                    it.copy(
                        geminiKeyInput = key,
                        hasGeminiKey = key.isNotBlank(),
                        connectionTestMessage = null,
                        connectionTestSuccess = null,
                        statusMessage = if (key.isBlank()) "Gemini API key cleared" else "Gemini key encrypted & saved"
                    )
                }
            }

            is SettingsUiEvent.UpdateDeepseekKeyInput -> {
                draftFlow.update { it.copy(deepseekKeyInput = event.value) }
            }

            is SettingsUiEvent.SelectDeepseekModel -> viewModelScope.launch {
                settingsRepository.setDeepseekSettings(draftFlow.value.deepseekKeyInput, event.model)
            }

            SettingsUiEvent.SaveDeepseekKey -> viewModelScope.launch {
                val key = draftFlow.value.deepseekKeyInput.trim()
                val model = latestSettings.deepseekModel
                settingsRepository.setDeepseekSettings(key, model)
                draftFlow.update {
                    it.copy(
                        deepseekKeyInput = key,
                        hasDeepseekKey = key.isNotBlank(),
                        connectionTestMessage = null,
                        connectionTestSuccess = null,
                        statusMessage = if (key.isBlank()) "DeepSeek API key cleared" else "DeepSeek key encrypted & saved"
                    )
                }
            }

            SettingsUiEvent.TestAiConnection -> runConnectionTest()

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
                loadSecureSettings()
            }
        }
    }

    private fun runConnectionTest() {
        val draft = draftFlow.value
        val settings = latestSettings
        draftFlow.update {
            it.copy(
                isTestingConnection = true,
                connectionTestMessage = "Testing connection...",
                connectionTestSuccess = null
            )
        }
        viewModelScope.launch {
            val result = when (settings.aiProvider) {
                AiProvider.GEMINI -> settingsRepository.testGeminiApiKey(
                    apiKey = draft.geminiKeyInput,
                    model = settings.geminiModel
                )
                AiProvider.DEEPSEEK -> settingsRepository.testDeepseekApiKey(
                    apiKey = draft.deepseekKeyInput,
                    model = settings.deepseekModel
                )
                AiProvider.HYBRID -> {
                    val geminiRes = if (draft.geminiKeyInput.isNotBlank()) {
                        settingsRepository.testGeminiApiKey(draft.geminiKeyInput, settings.geminiModel)
                    } else null
                    val deepseekRes = if (draft.deepseekKeyInput.isNotBlank()) {
                        settingsRepository.testDeepseekApiKey(draft.deepseekKeyInput, settings.deepseekModel)
                    } else null
                    when {
                        geminiRes == null && deepseekRes == null ->
                            Result.failure(IllegalArgumentException("Enter a Gemini or DeepSeek API key first."))
                        geminiRes != null && geminiRes.isFailure -> geminiRes
                        deepseekRes != null && deepseekRes.isFailure -> deepseekRes
                        else -> Result.success(
                            listOfNotNull(geminiRes?.getOrNull(), deepseekRes?.getOrNull())
                                .joinToString(" • ")
                        )
                    }
                }
            }

            draftFlow.update {
                it.copy(
                    isTestingConnection = false,
                    connectionTestMessage = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "Connection failed" }
                    ),
                    connectionTestSuccess = result.isSuccess
                )
            }
        }
    }
}
