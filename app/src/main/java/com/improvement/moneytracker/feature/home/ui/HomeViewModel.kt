package com.improvement.moneytracker.feature.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.HOUSEHOLD_LEDGER_ID
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.ledger.ui.LedgerViewModel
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val insightsRepository: InsightsRepository,
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val budgetBillRepository: BudgetBillRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private data class InsightsBundle(
        val safeToSpend: SafeToSpendSummary,
        val cashflow: MonthlyCashflowSummary,
        val coachInsight: FinanceCoachInsight,
        val bills: List<BillWithComputedStatus>,
        val settings: MoneySettingsSnapshot
    )

    private data class LedgerBundle(
        val wallets: List<WalletWithBalance>,
        val transactions: List<TransactionModel>,
        val categories: List<CategoryModel>
    )

    private data class LocalUiOverlay(
        val inspectingWalletId: Long? = null,
        val inspectingTransactionId: Long? = null,
        val isPayingBill: Boolean = false
    )

    private val uiOverlay = MutableStateFlow(LocalUiOverlay())
    private val retryTrigger = MutableStateFlow(0)
    private val deletedUndoCache = LinkedHashMap<Long, TransactionModel>()

    private val _effects = MutableSharedFlow<HomeEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<HomeEffect> = _effects.asSharedFlow()

    private val insightsFlow = combine(
        insightsRepository.observeSafeToSpendSummary(),
        insightsRepository.observeMonthlyCashflow(),
        insightsRepository.observeLocalCoachInsight(),
        budgetBillRepository.observeBillsWithStatus(),
        settingsRepository.settingsFlow
    ) { safeToSpend, cashflow, coachInsight, bills, settings ->
        InsightsBundle(
            safeToSpend = safeToSpend,
            cashflow = cashflow,
            coachInsight = coachInsight,
            bills = bills,
            settings = settings
        )
    }

    private val ledgerFlow = combine(
        walletRepository.observeWalletsWithBalance(),
        transactionRepository.observeTransactions(),
        transactionRepository.observeAllCategories()
    ) { wallets, transactions, categories ->
        LedgerBundle(
            wallets = wallets,
            transactions = transactions,
            categories = categories
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        insightsFlow,
        ledgerFlow,
        uiOverlay,
        retryTrigger
    ) { insights, ledger, overlay, _ ->
        buildSuccessState(insights, ledger, overlay) as HomeUiState
    }.catch { throwable ->
        emit(HomeUiState.Error(throwable.message ?: "Unable to load home summary."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState.Loading
    )

    fun undoDelete(transactionId: Long) {
        val deleted = deletedUndoCache.remove(transactionId) ?: return
        viewModelScope.launch {
            runCatching {
                transactionRepository.upsertTransaction(deleted)
            }.onSuccess {
                _effects.tryEmit(HomeEffect.ShowMessage("Restored transaction"))
            }.onFailure { err ->
                _effects.tryEmit(HomeEffect.ShowMessage(err.message ?: "Could not restore transaction"))
            }
        }
    }

    fun onEvent(event: HomeUiEvent) {
        when (event) {
            HomeUiEvent.ToggleBalanceMask -> {
                viewModelScope.launch {
                    runCatching { settingsRepository.toggleHideAmountsPrivacyMode() }
                }
            }

            HomeUiEvent.CycleTheme -> {
                val currentMode = (uiState.value as? HomeUiState.Success)?.data?.themeMode ?: ThemeMode.LIGHT
                val nextMode = when (currentMode) {
                    ThemeMode.LIGHT -> ThemeMode.DARK
                    ThemeMode.DARK -> ThemeMode.PINK
                    ThemeMode.PINK -> ThemeMode.LIGHT
                }
                viewModelScope.launch {
                    runCatching { settingsRepository.setThemeMode(nextMode) }
                }
            }

            HomeUiEvent.ToggleLedgerSlot -> {
                val currentLedger = (uiState.value as? HomeUiState.Success)?.data?.activeLedgerId
                    ?: DEFAULT_LEDGER_ID
                val nextLedger = if (currentLedger == DEFAULT_LEDGER_ID) {
                    HOUSEHOLD_LEDGER_ID
                } else {
                    DEFAULT_LEDGER_ID
                }
                viewModelScope.launch {
                    runCatching { settingsRepository.setActiveLedgerId(nextLedger) }
                }
            }

            HomeUiEvent.OpenSettings -> _effects.tryEmit(HomeEffect.OpenSettings)
            HomeUiEvent.OpenCoachSheet -> _effects.tryEmit(HomeEffect.OpenCoachSheet)
            HomeUiEvent.OpenAddFirstExpense -> _effects.tryEmit(HomeEffect.OpenQuickAddExpense())
            HomeUiEvent.OpenAllTransactions -> _effects.tryEmit(HomeEffect.NavigateToLedger)
            HomeUiEvent.OpenManageWallets -> {
                uiOverlay.update { it.copy(inspectingWalletId = null) }
                _effects.tryEmit(HomeEffect.NavigateToPlan)
            }

            is HomeUiEvent.PayBill -> payBill(event.billId)
            is HomeUiEvent.OpenPayBillSheet -> _effects.tryEmit(HomeEffect.OpenQuickAddPayBill(event.bill))
            is HomeUiEvent.InspectWallet -> uiOverlay.update {
                it.copy(inspectingWalletId = event.wallet.wallet.id)
            }
            HomeUiEvent.DismissInspectWallet -> uiOverlay.update {
                it.copy(inspectingWalletId = null)
            }
            is HomeUiEvent.QuickExpenseFromWallet -> {
                uiOverlay.update { it.copy(inspectingWalletId = null) }
                _effects.tryEmit(HomeEffect.OpenQuickAddExpense(walletId = event.walletId))
            }
            is HomeUiEvent.QuickTransferFromWallet -> {
                uiOverlay.update { it.copy(inspectingWalletId = null) }
                _effects.tryEmit(HomeEffect.OpenQuickAddTransfer(fromWalletId = event.walletId))
            }
            is HomeUiEvent.InspectTransaction -> uiOverlay.update {
                it.copy(inspectingTransactionId = event.item.transaction.id)
            }
            HomeUiEvent.DismissInspectTransaction -> uiOverlay.update {
                it.copy(inspectingTransactionId = null)
            }
            is HomeUiEvent.EditTransaction -> {
                uiOverlay.update { it.copy(inspectingTransactionId = null) }
                _effects.tryEmit(HomeEffect.OpenEditTransaction(event.transaction))
            }
            is HomeUiEvent.DeleteTransaction -> deleteTransaction(event.transaction)
            is HomeUiEvent.UndoDelete -> undoDelete(event.transactionId)
            HomeUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun payBill(billId: Long) {
        val currentState = uiState.value as? HomeUiState.Success
        if (currentState?.data?.isPayingBill == true) return
        val billName = currentState?.data?.priorityBill?.bill?.name ?: "Bill"
        uiOverlay.update { it.copy(isPayingBill = true) }
        viewModelScope.launch {
            runCatching {
                budgetBillRepository.markBillPaid(billId = billId)
            }.onSuccess { txId ->
                uiOverlay.update { it.copy(isPayingBill = false) }
                _effects.tryEmit(
                    HomeEffect.ShowMessage(
                        message = "Marked $billName as paid",
                        undoTransactionId = txId
                    )
                )
            }.onFailure { err ->
                uiOverlay.update { it.copy(isPayingBill = false) }
                _effects.tryEmit(HomeEffect.ShowMessage(err.message ?: "Could not mark bill paid"))
            }
        }
    }

    private fun deleteTransaction(tx: TransactionModel) {
        uiOverlay.update { it.copy(inspectingTransactionId = null) }
        deletedUndoCache[tx.id] = tx
        viewModelScope.launch {
            runCatching {
                transactionRepository.deleteTransaction(tx.id)
            }.onSuccess {
                val label = tx.merchant.ifBlank { tx.type.label }
                _effects.tryEmit(
                    HomeEffect.ShowMessage(
                        message = "Deleted $label",
                        undoTransactionId = tx.id
                    )
                )
            }.onFailure { err ->
                deletedUndoCache.remove(tx.id)
                _effects.tryEmit(HomeEffect.ShowMessage(err.message ?: "Failed to delete transaction"))
            }
        }
    }

    private fun buildSuccessState(
        insights: InsightsBundle,
        ledger: LedgerBundle,
        overlay: LocalUiOverlay
    ): HomeUiState.Success {
        val walletsById = ledger.wallets.associateBy { it.wallet.id }
        val categoriesById = ledger.categories.associateBy { it.id }

        val recentItems = ledger.transactions
            .sortedWith(
                compareByDescending<TransactionModel> { it.epochDay }
                    .thenByDescending { it.timestampMillis }
                    .thenByDescending { it.id }
            )
            .take(5)
            .map { tx -> LedgerViewModel.mapTransactionToUi(tx, walletsById, categoriesById) }

        val priorityBill = insights.bills
            .asSequence()
            .filter { it.bill.isActive && it.status != BillStatus.PAID }
            .filter { it.status == BillStatus.OVERDUE || it.status == BillStatus.DUE_SOON || it.daysUntilDue <= 7L }
            .sortedWith(
                compareBy<BillWithComputedStatus> {
                    when (it.status) {
                        BillStatus.OVERDUE -> 0
                        BillStatus.DUE_SOON -> 1
                        BillStatus.UPCOMING -> 2
                        BillStatus.PAID -> 3
                    }
                }.thenBy { it.dueEpochDay }
            )
            .firstOrNull()

        val today = LocalDate.ofEpochDay(CalendarUtils.todayEpochDay())
        val dateSubtitle = today.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        val ledgerLabel = if (insights.settings.activeLedgerId == HOUSEHOLD_LEDGER_ID) {
            "Household"
        } else {
            "Personal"
        }

        val inspectingWallet = overlay.inspectingWalletId?.let { wid ->
            ledger.wallets.firstOrNull { it.wallet.id == wid }
        }
        val inspectingTx = overlay.inspectingTransactionId?.let { tid ->
            recentItems.firstOrNull { it.transaction.id == tid }
                ?: ledger.transactions.firstOrNull { it.id == tid }?.let {
                    LedgerViewModel.mapTransactionToUi(it, walletsById, categoriesById)
                }
        }

        return HomeUiState.Success(
            HomeData(
                greetingTitle = greetingForHour(LocalTime.now().hour),
                dateSubtitle = dateSubtitle,
                activeLedgerId = insights.settings.activeLedgerId,
                activeLedgerLabel = ledgerLabel,
                themeMode = insights.settings.themeMode,
                currencyCode = insights.settings.currencyCode,
                privacyMasked = insights.settings.hideAmountsPrivacyMode,
                safeToSpend = insights.safeToSpend,
                monthlyCashflow = insights.cashflow,
                priorityBill = priorityBill,
                coachInsight = insights.coachInsight,
                wallets = ledger.wallets,
                recentTransactions = recentItems,
                categoriesById = categoriesById,
                inspectingWallet = inspectingWallet,
                inspectingTransaction = inspectingTx,
                isPayingBill = overlay.isPayingBill
            )
        )
    }

    private fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
