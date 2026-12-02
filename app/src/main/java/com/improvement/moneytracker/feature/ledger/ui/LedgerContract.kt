package com.improvement.moneytracker.feature.ledger.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import java.time.YearMonth

@Immutable
data class TransactionItemUi(
    val transaction: TransactionModel,
    val title: String,
    val subtitle: String,
    val categoryName: String,
    val categoryColorHex: String,
    val categoryIconKey: String,
    val walletName: String,
    val toWalletName: String? = null,
    val splitLabels: List<String> = emptyList()
)

@Immutable
data class LedgerDayGroup(
    val epochDay: Long,
    val headerLabel: String,
    val dailyNetMinor: Long,
    val items: List<TransactionItemUi>
)

@Immutable
sealed interface LedgerUiState {
    data object Loading : LedgerUiState

    @Immutable
    data class Success(
        val selectedMonth: YearMonth,
        val monthLabel: String,
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val privacyMasked: Boolean = false,
        val isSearchExpanded: Boolean = false,
        val searchQuery: String = "",
        val selectedTypeFilter: TransactionType? = null,
        val isTagsExpanded: Boolean = false,
        val selectedTagId: Long? = null,
        val hasReceiptOnly: Boolean = false,
        val selectedCategoryId: Long? = null,
        val selectedCategoryName: String? = null,
        val availableTags: List<TagModel> = emptyList(),
        val categoriesById: Map<Long, CategoryModel> = emptyMap(),
        val monthlyCashflow: MonthlyCashflowSummary,
        val dayGroups: List<LedgerDayGroup> = emptyList(),
        val totalMatchingCount: Int = 0,
        val recurringRulesCount: Int = 0,
        val pendingRecurringCount: Int = 0,
        val inspectingTransaction: TransactionItemUi? = null
    ) : LedgerUiState

    @Immutable
    data class Error(val message: String) : LedgerUiState
}

@Immutable
sealed interface LedgerUiEvent {
    data object PreviousMonth : LedgerUiEvent
    data object NextMonth : LedgerUiEvent
    data object ToggleSearch : LedgerUiEvent
    data class UpdateSearchQuery(val query: String) : LedgerUiEvent
    data class SelectTypeFilter(val type: TransactionType?) : LedgerUiEvent
    data object ToggleTagsPanel : LedgerUiEvent
    data class SelectTagFilter(val tagId: Long?) : LedgerUiEvent
    data object ToggleHasReceipt : LedgerUiEvent
    data class SelectCategoryFilter(val categoryId: Long?) : LedgerUiEvent
    data object ClearAllFilters : LedgerUiEvent
    data class InspectTransaction(val item: TransactionItemUi) : LedgerUiEvent
    data object DismissInspect : LedgerUiEvent
    data class EditTransaction(val transaction: TransactionModel) : LedgerUiEvent
    data class DeleteTransaction(val transaction: TransactionModel) : LedgerUiEvent
    data class UndoDelete(val transactionId: Long) : LedgerUiEvent
    data object OpenAddTransaction : LedgerUiEvent
    data object OpenRecurringRules : LedgerUiEvent
    data object Retry : LedgerUiEvent
}

@Immutable
sealed interface LedgerEffect {
    data class ShowMessage(
        val message: String,
        val undoTransactionId: Long? = null
    ) : LedgerEffect
    data class OpenEdit(val transaction: TransactionModel) : LedgerEffect
    data object OpenAdd : LedgerEffect
    data object OpenRecurringRules : LedgerEffect
}
