package com.improvement.moneytracker.feature.plan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.GoalRepository
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.SavingsGoalProgress
import com.improvement.moneytracker.domain.WalletWithBalance
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanViewModel @Inject constructor(
    private val walletRepository: WalletRepository,
    private val budgetBillRepository: BudgetBillRepository,
    private val goalRepository: GoalRepository,
    private val insightsRepository: InsightsRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _selectedSegment = MutableStateFlow(PlanSegment.WALLETS)
    private val _retryTrigger = MutableStateFlow(0)

    private val _effects = MutableSharedFlow<PlanEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<PlanEffect> = _effects.asSharedFlow()

    private val walletsAndSummaryFlow = combine(
        walletRepository.observeWalletsWithBalance(),
        insightsRepository.observeNetWorthSummary(),
        insightsRepository.observeSafeToSpendSummary(),
        insightsRepository.observeMonthlyCashflow()
    ) { wallets, netWorth, safeToSpend, cashflow ->
        WalletsBundle(
            wallets = wallets,
            netWorth = netWorth,
            safeToSpend = safeToSpend,
            cashflow = cashflow
        )
    }

    private val planningDataFlow = combine(
        budgetBillRepository.observeBudgetProgressForCurrentCycle(),
        budgetBillRepository.observeBillsWithStatus(),
        goalRepository.observeGoalsProgress(),
        transactionRepository.observeCategories()
    ) { budgetProgress, bills, goals, categories ->
        PlanningBundle(
            budgetProgress = budgetProgress,
            bills = bills,
            goals = goals,
            categories = categories
        )
    }

    private val settingsAndControlFlow = combine(
        settingsRepository.settingsFlow,
        _selectedSegment
    ) { settings, segment ->
        SettingsControlBundle(settings = settings, segment = segment)
    }

    val uiState: StateFlow<PlanUiState> = _retryTrigger
        .flatMapLatest {
            combine(
                walletsAndSummaryFlow,
                planningDataFlow,
                settingsAndControlFlow
            ) { walletsBundle, planningBundle, controls ->
                buildSuccessState(walletsBundle, planningBundle, controls) as PlanUiState
            }
                .flowOn(Dispatchers.Default)
                .catch { throwable ->
                    emit(PlanUiState.Error(throwable.message ?: "Unable to load financial plan."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlanUiState.Loading
        )

    fun selectInitialSegment(segment: PlanSegment) {
        _selectedSegment.value = segment
    }

    fun onEvent(event: PlanUiEvent) {
        when (event) {
            is PlanUiEvent.SelectSegment -> _selectedSegment.value = event.segment

            is PlanUiEvent.SaveWallet -> viewModelScope.launch {
                runCatching { walletRepository.upsertWallet(event.wallet) }
                    .onSuccess {
                        val action = if (event.wallet.id == 0L) "added" else "updated"
                        _effects.tryEmit(PlanEffect.ShowSnackbar("Wallet ${event.wallet.name} $action"))
                    }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not save wallet"))
                    }
            }

            is PlanUiEvent.ReconcileWallet -> viewModelScope.launch {
                runCatching {
                    walletRepository.reconcileWalletBalance(
                        walletId = event.walletId,
                        targetBalanceMinor = event.targetBalanceMinor,
                        note = event.note
                    )
                }.onSuccess { txId ->
                    val message = if (txId != null) {
                        "Balance reconciled"
                    } else {
                        "Balance already matches target"
                    }
                    _effects.tryEmit(PlanEffect.ShowSnackbar(message))
                }.onFailure {
                    _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not reconcile balance"))
                }
            }

            is PlanUiEvent.ArchiveWallet -> viewModelScope.launch {
                runCatching { walletRepository.archiveWallet(event.walletId, event.archived) }
                    .onSuccess {
                        _effects.tryEmit(
                            PlanEffect.ShowSnackbar(if (event.archived) "Wallet archived" else "Wallet restored")
                        )
                    }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not update wallet"))
                    }
            }

            is PlanUiEvent.DeleteWallet -> viewModelScope.launch {
                runCatching { walletRepository.deleteWallet(event.walletId) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Wallet deleted")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not delete wallet"))
                    }
            }

            is PlanUiEvent.ApplyAutoBudget -> viewModelScope.launch {
                runCatching {
                    budgetBillRepository.applyAutoBudgetAllocation(
                        monthlyNetIncomeMinor = event.monthlyNetIncomeMinor,
                        allocations = event.allocations
                    )
                    val currentBudgets = budgetBillRepository.observeBudgetsForCurrentCycle().first()
                    currentBudgets
                        .filter { it.rolloverEnabled != event.rolloverEnabled }
                        .forEach { budget ->
                            budgetBillRepository.upsertBudget(
                                budget.copy(rolloverEnabled = event.rolloverEnabled)
                            )
                        }
                }.onSuccess {
                    _effects.tryEmit(PlanEffect.ShowSnackbar("50/30/20 budget applied"))
                }.onFailure {
                    _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not apply budget"))
                }
            }

            is PlanUiEvent.SaveBudget -> viewModelScope.launch {
                runCatching { budgetBillRepository.upsertBudget(event.budget) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Budget saved")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not save budget"))
                    }
            }

            is PlanUiEvent.DeleteBudget -> viewModelScope.launch {
                runCatching { budgetBillRepository.deleteBudget(event.budgetId) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Budget removed")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not remove budget"))
                    }
            }

            is PlanUiEvent.SaveBill -> viewModelScope.launch {
                runCatching { budgetBillRepository.upsertBill(event.bill) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Bill ${event.bill.name} saved")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not save bill"))
                    }
            }

            is PlanUiEvent.DeleteBill -> viewModelScope.launch {
                runCatching { budgetBillRepository.deleteBill(event.billId) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Bill deleted")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not delete bill"))
                    }
            }

            is PlanUiEvent.MarkBillPaid -> viewModelScope.launch {
                runCatching { budgetBillRepository.markBillPaid(event.billId) }
                    .onSuccess { txId ->
                        val msg = if (txId != null) "Bill marked as paid" else "Bill not found"
                        _effects.tryEmit(PlanEffect.ShowSnackbar(msg))
                    }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not mark bill paid"))
                    }
            }

            is PlanUiEvent.SaveGoal -> viewModelScope.launch {
                runCatching { goalRepository.upsertGoal(event.goal) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Goal ${event.goal.name} saved")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not save goal"))
                    }
            }

            is PlanUiEvent.DeleteGoal -> viewModelScope.launch {
                runCatching { goalRepository.deleteGoal(event.goalId) }
                    .onSuccess { _effects.tryEmit(PlanEffect.ShowSnackbar("Goal deleted")) }
                    .onFailure {
                        _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not delete goal"))
                    }
            }

            is PlanUiEvent.ContributeToGoal -> viewModelScope.launch {
                runCatching {
                    goalRepository.addContribution(
                        goalId = event.goalId,
                        amountMinor = event.amountMinor,
                        sourceWalletId = event.sourceWalletId,
                        note = event.note
                    )
                }.onSuccess {
                    _effects.tryEmit(PlanEffect.ShowSnackbar("Contribution added"))
                }.onFailure {
                    _effects.tryEmit(PlanEffect.ShowSnackbar(it.message ?: "Could not add contribution"))
                }
            }

            is PlanUiEvent.PayCreditCard -> {
                _effects.tryEmit(
                    PlanEffect.NavigateToPayCard(
                        creditCardWalletId = event.creditCardWalletId,
                        owedMinor = event.owedMinor
                    )
                )
            }

            PlanUiEvent.OpenSettings -> {
                _effects.tryEmit(PlanEffect.OpenSettings)
            }

            PlanUiEvent.Retry -> {
                _retryTrigger.value += 1
            }
        }
    }

    private fun buildSuccessState(
        walletsBundle: WalletsBundle,
        planningBundle: PlanningBundle,
        controls: SettingsControlBundle
    ): PlanUiState.Success {
        val activeWallets = walletsBundle.wallets
            .filter { !it.wallet.isArchived }
            .sortedWith(compareBy({ it.wallet.sortOrder }, { it.wallet.name }))

        val cashEWalletGroup = activeWallets.filter {
            it.wallet.type == WalletType.CASH || it.wallet.type == WalletType.E_WALLET
        }
        val bankVaultGroup = activeWallets.filter {
            it.wallet.type == WalletType.BANK || it.wallet.type == WalletType.SAVINGS_VAULT
        }
        val creditCardGroup = activeWallets.filter {
            it.wallet.type == WalletType.CREDIT_CARD
        }

        val overallBudget = planningBundle.budgetProgress.firstOrNull { it.budget.categoryId == null }
        val categoryBudgets = planningBundle.budgetProgress
            .filter { it.budget.categoryId != null }
            .sortedByDescending { it.progressRatio }

        val totalLimit = overallBudget?.effectiveLimitMinor
            ?: categoryBudgets.sumOf { it.effectiveLimitMinor }
        val totalSpent = overallBudget?.spentMinor
            ?: walletsBundle.cashflow.expenseMinor

        val sortedBills = planningBundle.bills.sortedWith(
            compareBy<BillWithComputedStatus> { it.status == com.improvement.moneytracker.core.model.BillStatus.PAID }
                .thenBy { it.dueEpochDay }
        )

        val sortedGoals = planningBundle.goals.sortedWith(
            compareBy<SavingsGoalProgress> { it.goal.isCompleted }
                .thenByDescending { it.progressRatio }
        )

        val expenseCategories = planningBundle.categories
            .filter { it.type == CategoryType.EXPENSE && !it.isArchived }
            .sortedWith(compareBy({ it.sortOrder }, { it.name }))

        return PlanUiState.Success(
            selectedSegment = controls.segment,
            currencyCode = controls.settings.currencyCode,
            hideAmounts = controls.settings.hideAmountsPrivacyMode,
            netWorth = walletsBundle.netWorth,
            cashEWalletGroup = cashEWalletGroup,
            bankVaultGroup = bankVaultGroup,
            creditCardGroup = creditCardGroup,
            allWallets = activeWallets,
            overallBudget = overallBudget,
            categoryBudgets = categoryBudgets,
            totalMonthlyBudgetLimitMinor = totalLimit,
            totalMonthlySpentMinor = totalSpent,
            monthlyIncomeMinor = walletsBundle.cashflow.incomeMinor,
            bills = sortedBills,
            goals = sortedGoals,
            totalEarmarkedSavingsMinor = sortedGoals.sumOf { it.goal.savedAmountMinor },
            totalGoalsTargetMinor = sortedGoals.sumOf { it.goal.targetAmountMinor },
            expenseCategories = expenseCategories,
            safeToSpend = walletsBundle.safeToSpend
        )
    }

    private data class WalletsBundle(
        val wallets: List<WalletWithBalance>,
        val netWorth: NetWorthSummary,
        val safeToSpend: SafeToSpendSummary,
        val cashflow: MonthlyCashflowSummary
    )

    private data class PlanningBundle(
        val budgetProgress: List<CategoryBudgetProgress>,
        val bills: List<BillWithComputedStatus>,
        val goals: List<SavingsGoalProgress>,
        val categories: List<CategoryModel>
    )

    private data class SettingsControlBundle(
        val settings: MoneySettingsSnapshot,
        val segment: PlanSegment
    )
}
