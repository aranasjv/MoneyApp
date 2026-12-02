package com.improvement.moneytracker.feature.plan.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.domain.AutoBudgetAllocationItem
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.SavingsGoalProgress
import com.improvement.moneytracker.domain.WalletWithBalance

enum class PlanEditorMode(val label: String) {
    BUDGET_50_30_20("50/30/20 Budget"),
    BILL("Bill"),
    GOAL("Goal")
}

@Immutable
sealed interface PlanUiState {
    data object Loading : PlanUiState

    @Immutable
    data class Error(val message: String) : PlanUiState

    @Immutable
    data class Success(
        val selectedSegment: PlanSegment = PlanSegment.WALLETS,
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val hideAmounts: Boolean = false,
        val netWorth: NetWorthSummary,
        val cashEWalletGroup: List<WalletWithBalance>,
        val bankVaultGroup: List<WalletWithBalance>,
        val creditCardGroup: List<WalletWithBalance>,
        val allWallets: List<WalletWithBalance>,
        val overallBudget: CategoryBudgetProgress?,
        val categoryBudgets: List<CategoryBudgetProgress>,
        val totalMonthlyBudgetLimitMinor: Long,
        val totalMonthlySpentMinor: Long,
        val monthlyIncomeMinor: Long,
        val bills: List<BillWithComputedStatus>,
        val goals: List<SavingsGoalProgress>,
        val totalEarmarkedSavingsMinor: Long,
        val totalGoalsTargetMinor: Long,
        val expenseCategories: List<CategoryModel>,
        val safeToSpend: SafeToSpendSummary
    ) : PlanUiState
}

@Immutable
sealed interface PlanEffect {
    data class ShowSnackbar(val message: String) : PlanEffect
    data class NavigateToPayCard(
        val creditCardWalletId: Long,
        val owedMinor: Long
    ) : PlanEffect
    data object OpenSettings : PlanEffect
}

sealed interface PlanUiEvent {
    data class SelectSegment(val segment: PlanSegment) : PlanUiEvent
    data class SaveWallet(val wallet: WalletModel) : PlanUiEvent
    data class ReconcileWallet(
        val walletId: Long,
        val targetBalanceMinor: Long,
        val note: String
    ) : PlanUiEvent
    data class ArchiveWallet(val walletId: Long, val archived: Boolean) : PlanUiEvent
    data class DeleteWallet(val walletId: Long) : PlanUiEvent
    data class ApplyAutoBudget(
        val monthlyNetIncomeMinor: Long,
        val allocations: List<AutoBudgetAllocationItem>,
        val rolloverEnabled: Boolean = false
    ) : PlanUiEvent
    data class SaveBudget(val budget: BudgetModel) : PlanUiEvent
    data class DeleteBudget(val budgetId: Long) : PlanUiEvent
    data class SaveBill(val bill: BillModel) : PlanUiEvent
    data class DeleteBill(val billId: Long) : PlanUiEvent
    data class MarkBillPaid(val billId: Long) : PlanUiEvent
    data class SaveGoal(val goal: SavingsGoalModel) : PlanUiEvent
    data class DeleteGoal(val goalId: Long) : PlanUiEvent
    data class ContributeToGoal(
        val goalId: Long,
        val amountMinor: Long,
        val sourceWalletId: Long? = null,
        val note: String = ""
    ) : PlanUiEvent
    data class PayCreditCard(val creditCardWalletId: Long, val owedMinor: Long) : PlanUiEvent
    data object OpenSettings : PlanUiEvent
    data object Retry : PlanUiEvent
}
