package com.improvement.moneytracker.feature.ledger.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.RecurringRuleModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.repository.RecurringRuleRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.domain.usecase.ApplyRecurringRulesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class RecurringRuleFormDraft(
    val isOpen: Boolean = false,
    val title: String = "",
    val amountText: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val walletId: Long? = null,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val autoPost: Boolean = true,
    val isSaving: Boolean = false,
    val validationError: String? = null
)

@Immutable
sealed interface RecurringRulesUiState {
    data object Loading : RecurringRulesUiState

    @Immutable
    data class Success(
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val pendingTransactions: List<TransactionItemUi> = emptyList(),
        val rules: List<RecurringRuleModel> = emptyList(),
        val wallets: List<WalletWithBalance> = emptyList(),
        val walletsById: Map<Long, WalletWithBalance> = emptyMap(),
        val categories: List<CategoryModel> = emptyList(),
        val categoriesById: Map<Long, CategoryModel> = emptyMap(),
        val form: RecurringRuleFormDraft = RecurringRuleFormDraft(),
        val isRunningDueCheck: Boolean = false
    ) : RecurringRulesUiState

    @Immutable
    data class Error(val message: String) : RecurringRulesUiState
}

@Immutable
sealed interface RecurringRulesUiEvent {
    data class ApprovePending(val transactionId: Long) : RecurringRulesUiEvent
    data class SkipPending(val transactionId: Long) : RecurringRulesUiEvent
    data class ToggleRuleActive(val ruleId: Long, val active: Boolean) : RecurringRulesUiEvent
    data class DeleteRule(val ruleId: Long) : RecurringRulesUiEvent
    data object RunDueRulesNow : RecurringRulesUiEvent
    data object ToggleAddForm : RecurringRulesUiEvent
    data class UpdateTitle(val title: String) : RecurringRulesUiEvent
    data class UpdateAmountText(val amountText: String) : RecurringRulesUiEvent
    data class SelectType(val type: TransactionType) : RecurringRulesUiEvent
    data class SelectFrequency(val frequency: RecurringFrequency) : RecurringRulesUiEvent
    data class SelectWallet(val walletId: Long) : RecurringRulesUiEvent
    data class SelectToWallet(val walletId: Long) : RecurringRulesUiEvent
    data class SelectCategory(val categoryId: Long) : RecurringRulesUiEvent
    data class ToggleAutoPost(val autoPost: Boolean) : RecurringRulesUiEvent
    data object SaveRule : RecurringRulesUiEvent
    data object Retry : RecurringRulesUiEvent
}

@Immutable
sealed interface RecurringRulesEffect {
    data class ShowMessage(val message: String) : RecurringRulesEffect
}

@HiltViewModel
class RecurringRulesViewModel @Inject constructor(
    private val recurringRuleRepository: RecurringRuleRepository,
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val applyRecurringRulesUseCase: ApplyRecurringRulesUseCase
) : ViewModel() {

    private data class RepoData(
        val rules: List<RecurringRuleModel>,
        val pendingTransactions: List<TransactionModel>,
        val wallets: List<WalletWithBalance>,
        val categories: List<CategoryModel>,
        val settings: MoneySettingsSnapshot
    )

    private val formDraft = MutableStateFlow(RecurringRuleFormDraft())
    private val isRunningDue = MutableStateFlow(false)
    private val retryTrigger = MutableStateFlow(0)

    private val _effects = MutableSharedFlow<RecurringRulesEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<RecurringRulesEffect> = _effects.asSharedFlow()

    private val repoFlow = combine(
        recurringRuleRepository.observeRecurringRules(),
        recurringRuleRepository.observePendingRecurringTransactions(),
        walletRepository.observeWalletsWithBalance(),
        transactionRepository.observeCategories(),
        settingsRepository.settingsFlow
    ) { rules, pending, wallets, categories, settings ->
        RepoData(
            rules = rules,
            pendingTransactions = pending,
            wallets = wallets,
            categories = categories,
            settings = settings
        )
    }

    val uiState: StateFlow<RecurringRulesUiState> = combine(
        repoFlow,
        formDraft,
        isRunningDue,
        retryTrigger
    ) { repo, form, runningDue, _ ->
        buildSuccessState(repo, form, runningDue) as RecurringRulesUiState
    }.catch { throwable ->
        emit(RecurringRulesUiState.Error(throwable.message ?: "Unable to load recurring rules."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecurringRulesUiState.Loading
    )

    fun onEvent(event: RecurringRulesUiEvent) {
        when (event) {
            is RecurringRulesUiEvent.ApprovePending -> viewModelScope.launch {
                runCatching { recurringRuleRepository.approvePendingTransaction(event.transactionId) }
                    .onSuccess { _effects.tryEmit(RecurringRulesEffect.ShowMessage("Approved recurring entry")) }
                    .onFailure { _effects.tryEmit(RecurringRulesEffect.ShowMessage(it.message ?: "Failed to approve")) }
            }

            is RecurringRulesUiEvent.SkipPending -> viewModelScope.launch {
                runCatching { recurringRuleRepository.dismissPendingTransaction(event.transactionId) }
                    .onSuccess { _effects.tryEmit(RecurringRulesEffect.ShowMessage("Skipped occurrence")) }
                    .onFailure { _effects.tryEmit(RecurringRulesEffect.ShowMessage(it.message ?: "Failed to skip")) }
            }

            is RecurringRulesUiEvent.ToggleRuleActive -> viewModelScope.launch {
                runCatching { recurringRuleRepository.setRuleActive(event.ruleId, event.active) }
            }

            is RecurringRulesUiEvent.DeleteRule -> viewModelScope.launch {
                runCatching { recurringRuleRepository.deleteRule(event.ruleId) }
                    .onSuccess { _effects.tryEmit(RecurringRulesEffect.ShowMessage("Deleted recurring rule")) }
            }

            RecurringRulesUiEvent.RunDueRulesNow -> runDueRules()

            RecurringRulesUiEvent.ToggleAddForm -> formDraft.update { current ->
                if (current.isOpen) {
                    RecurringRuleFormDraft(isOpen = false)
                } else {
                    RecurringRuleFormDraft(isOpen = true)
                }
            }

            is RecurringRulesUiEvent.UpdateTitle -> formDraft.update {
                it.copy(title = event.title, validationError = null)
            }
            is RecurringRulesUiEvent.UpdateAmountText -> formDraft.update {
                it.copy(amountText = event.amountText, validationError = null)
            }
            is RecurringRulesUiEvent.SelectType -> formDraft.update {
                it.copy(type = event.type, categoryId = null, validationError = null)
            }
            is RecurringRulesUiEvent.SelectFrequency -> formDraft.update {
                it.copy(frequency = event.frequency, validationError = null)
            }
            is RecurringRulesUiEvent.SelectWallet -> formDraft.update {
                it.copy(walletId = event.walletId, validationError = null)
            }
            is RecurringRulesUiEvent.SelectToWallet -> formDraft.update {
                it.copy(toWalletId = event.walletId, validationError = null)
            }
            is RecurringRulesUiEvent.SelectCategory -> formDraft.update {
                it.copy(categoryId = event.categoryId, validationError = null)
            }
            is RecurringRulesUiEvent.ToggleAutoPost -> formDraft.update {
                it.copy(autoPost = event.autoPost)
            }
            RecurringRulesUiEvent.SaveRule -> saveNewRule()
            RecurringRulesUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun runDueRules() {
        if (isRunningDue.value) return
        viewModelScope.launch {
            isRunningDue.value = true
            runCatching { applyRecurringRulesUseCase() }
                .onSuccess { count ->
                    val msg = if (count > 0) "Generated $count due entry(s)" else "All recurring rules are up to date"
                    _effects.tryEmit(RecurringRulesEffect.ShowMessage(msg))
                }
                .onFailure { err ->
                    _effects.tryEmit(RecurringRulesEffect.ShowMessage(err.message ?: "Could not check recurring rules"))
                }
            isRunningDue.value = false
        }
    }

    private fun saveNewRule() {
        val current = uiState.value as? RecurringRulesUiState.Success ?: return
        val form = current.form
        if (form.isSaving) return

        val title = form.title.trim()
        if (title.isEmpty()) {
            formDraft.update { it.copy(validationError = "Enter a rule title") }
            return
        }

        val amountMinor = ExpressionEvaluator.evaluatePositiveMinorOrZero(form.amountText)
        if (amountMinor <= 0L) {
            formDraft.update { it.copy(validationError = "Enter an amount greater than 0") }
            return
        }

        val walletId = form.walletId
        if (walletId == null) {
            formDraft.update { it.copy(validationError = "Select a wallet") }
            return
        }

        if (form.type == TransactionType.TRANSFER && (form.toWalletId == null || form.toWalletId == walletId)) {
            formDraft.update { it.copy(validationError = "Choose a different destination wallet") }
            return
        }

        formDraft.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val today = CalendarUtils.todayEpochDay()
            val rule = RecurringRuleModel(
                title = title,
                type = form.type,
                amountMinor = amountMinor,
                walletId = walletId,
                toWalletId = if (form.type == TransactionType.TRANSFER) form.toWalletId else null,
                categoryId = if (form.type == TransactionType.TRANSFER) null else form.categoryId,
                frequency = form.frequency,
                nextRunEpochDay = CalendarUtils.nextRecurringEpochDay(today, form.frequency),
                autoPost = form.autoPost,
                isActive = true
            )
            runCatching { recurringRuleRepository.upsertRule(rule) }
                .onSuccess {
                    formDraft.value = RecurringRuleFormDraft(isOpen = false)
                    _effects.tryEmit(RecurringRulesEffect.ShowMessage("Saved recurring rule \"$title\""))
                }
                .onFailure { err ->
                    formDraft.update {
                        it.copy(
                            isSaving = false,
                            validationError = err.message ?: "Could not save rule"
                        )
                    }
                }
        }
    }

    private fun buildSuccessState(
        repo: RepoData,
        form: RecurringRuleFormDraft,
        runningDue: Boolean
    ): RecurringRulesUiState.Success {
        val walletsById = repo.wallets.associateBy { it.wallet.id }
        val categoriesById = repo.categories.associateBy { it.id }

        val pendingUi = repo.pendingTransactions.map { tx ->
            LedgerViewModel.mapTransactionToUi(tx, walletsById, categoriesById)
        }

        val resolvedWalletId = form.walletId
            ?.takeIf { id -> repo.wallets.any { it.wallet.id == id } }
            ?: repo.wallets.firstOrNull()?.wallet?.id

        val resolvedToWalletId = if (form.type == TransactionType.TRANSFER) {
            form.toWalletId
                ?.takeIf { id -> id != resolvedWalletId && repo.wallets.any { it.wallet.id == id } }
                ?: repo.wallets.firstOrNull { it.wallet.id != resolvedWalletId }?.wallet?.id
        } else {
            form.toWalletId
        }

        val matchingCats = when (form.type) {
            TransactionType.INCOME -> repo.categories.filter { it.type == CategoryType.INCOME }
            TransactionType.TRANSFER,
            TransactionType.ADJUSTMENT -> emptyList()
            else -> repo.categories.filter { it.type == CategoryType.EXPENSE }
        }
        val resolvedCategoryId = form.categoryId
            ?.takeIf { id -> matchingCats.any { it.id == id } }
            ?: matchingCats.firstOrNull()?.id

        return RecurringRulesUiState.Success(
            currencyCode = repo.settings.currencyCode,
            pendingTransactions = pendingUi,
            rules = repo.rules,
            wallets = repo.wallets,
            walletsById = walletsById,
            categories = repo.categories,
            categoriesById = categoriesById,
            form = form.copy(
                walletId = resolvedWalletId,
                toWalletId = resolvedToWalletId,
                categoryId = resolvedCategoryId
            ),
            isRunningDueCheck = runningDue
        )
    }
}
