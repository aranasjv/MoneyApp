package com.improvement.moneytracker.feature.home.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.ledger.ui.TransactionItemUi

@Immutable
data class HomeData(
    val greetingTitle: String,
    val dateSubtitle: String,
    val activeLedgerId: String = DEFAULT_LEDGER_ID,
    val activeLedgerLabel: String = "Personal",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val privacyMasked: Boolean = false,
    val safeToSpend: SafeToSpendSummary,
    val monthlyCashflow: MonthlyCashflowSummary,
    val priorityBill: BillWithComputedStatus? = null,
    val coachInsight: FinanceCoachInsight,
    val wallets: List<WalletWithBalance> = emptyList(),
    val recentTransactions: List<TransactionItemUi> = emptyList(),
    val categoriesById: Map<Long, CategoryModel> = emptyMap(),
    val inspectingWallet: WalletWithBalance? = null,
    val inspectingTransaction: TransactionItemUi? = null,
    val isPayingBill: Boolean = false
)

@Immutable
sealed interface HomeUiState {
    data object Loading : HomeUiState

    @Immutable
    data class Success(val data: HomeData) : HomeUiState

    @Immutable
    data class Error(val message: String) : HomeUiState
}

@Immutable
sealed interface HomeUiEvent {
    data object ToggleBalanceMask : HomeUiEvent
    data object CycleTheme : HomeUiEvent
    data object ToggleLedgerSlot : HomeUiEvent
    data object OpenSettings : HomeUiEvent
    data object OpenCoachSheet : HomeUiEvent
    data object OpenAddFirstExpense : HomeUiEvent
    data object OpenAllTransactions : HomeUiEvent
    data object OpenManageWallets : HomeUiEvent
    data class PayBill(val billId: Long) : HomeUiEvent
    data class OpenPayBillSheet(val bill: BillWithComputedStatus) : HomeUiEvent
    data class InspectWallet(val wallet: WalletWithBalance) : HomeUiEvent
    data object DismissInspectWallet : HomeUiEvent
    data class QuickExpenseFromWallet(val walletId: Long) : HomeUiEvent
    data class QuickTransferFromWallet(val walletId: Long) : HomeUiEvent
    data class InspectTransaction(val item: TransactionItemUi) : HomeUiEvent
    data object DismissInspectTransaction : HomeUiEvent
    data class EditTransaction(val transaction: TransactionModel) : HomeUiEvent
    data class DeleteTransaction(val transaction: TransactionModel) : HomeUiEvent
    data class UndoDelete(val transactionId: Long) : HomeUiEvent
    data object Retry : HomeUiEvent
}

@Immutable
sealed interface HomeEffect {
    data class ShowMessage(
        val message: String,
        val undoTransactionId: Long? = null
    ) : HomeEffect
    data object OpenSettings : HomeEffect
    data object OpenCoachSheet : HomeEffect
    data object NavigateToLedger : HomeEffect
    data object NavigateToPlan : HomeEffect
    data class OpenQuickAddExpense(val walletId: Long? = null) : HomeEffect
    data class OpenQuickAddTransfer(val fromWalletId: Long? = null) : HomeEffect
    data class OpenQuickAddPayBill(val bill: BillWithComputedStatus) : HomeEffect
    data class OpenEditTransaction(val transaction: TransactionModel) : HomeEffect
}
