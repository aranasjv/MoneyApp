package com.improvement.moneytracker.feature.ledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.RecurringRuleModel
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.repository.RecurringRuleRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CashflowAggregator
import com.improvement.moneytracker.domain.WalletWithBalance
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val settingsRepository: SettingsRepository,
    private val recurringRuleRepository: RecurringRuleRepository
) : ViewModel() {

    private data class FilterState(
        val selectedMonth: YearMonth = YearMonth.now(),
        val isSearchExpanded: Boolean = false,
        val searchQuery: String = "",
        val selectedTypeFilter: TransactionType? = null,
        val isTagsExpanded: Boolean = false,
        val selectedTagId: Long? = null,
        val hasReceiptOnly: Boolean = false,
        val selectedCategoryId: Long? = null,
        val inspectingTransactionId: Long? = null
    )

    private data class RepoData(
        val transactions: List<TransactionModel>,
        val wallets: List<WalletWithBalance>,
        val categories: List<CategoryModel>,
        val tags: List<TagModel>,
        val settings: MoneySettingsSnapshot,
        val recurringRules: List<RecurringRuleModel>,
        val pendingRecurringCount: Int
    )

    private val filterState = MutableStateFlow(FilterState())
    private val retryTrigger = MutableStateFlow(0)
    private val deletedUndoCache = LinkedHashMap<Long, TransactionModel>()

    private val _effects = MutableSharedFlow<LedgerEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LedgerEffect> = _effects.asSharedFlow()

    private val recurringSummaryFlow = combine(
        recurringRuleRepository.observeRecurringRules(),
        recurringRuleRepository.observePendingRecurringTransactions()
    ) { rules, pending ->
        rules to pending.size
    }

    private val repoFlow = combine(
        transactionRepository.observeTransactions(),
        walletRepository.observeWalletsWithBalance(),
        transactionRepository.observeAllCategories(),
        transactionRepository.observeTags(),
        settingsRepository.settingsFlow
    ) { transactions, wallets, categories, tags, settings ->
        RepoData(
            transactions = transactions,
            wallets = wallets,
            categories = categories,
            tags = tags,
            settings = settings,
            recurringRules = emptyList(),
            pendingRecurringCount = 0
        )
    }.combine(recurringSummaryFlow) { repo, (rules, pendingCount) ->
        repo.copy(
            recurringRules = rules,
            pendingRecurringCount = pendingCount
        )
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        repoFlow,
        filterState,
        retryTrigger
    ) { repo, filters, _ ->
        buildSuccessState(repo, filters) as LedgerUiState
    }.catch { throwable ->
        emit(LedgerUiState.Error(throwable.message ?: "Unable to load ledger."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState.Loading
    )

    fun selectCategoryFilter(categoryId: Long?) {
        filterState.update {
            it.copy(
                selectedCategoryId = categoryId,
                selectedTypeFilter = if (categoryId != null) null else it.selectedTypeFilter
            )
        }
    }

    fun selectMonth(month: YearMonth) {
        filterState.update { it.copy(selectedMonth = month) }
    }

    fun selectMonthForEpochDay(epochDay: Long) {
        val date = LocalDate.ofEpochDay(epochDay)
        filterState.update {
            it.copy(
                selectedMonth = YearMonth.from(date),
                selectedCategoryId = null,
                selectedTypeFilter = null
            )
        }
    }

    fun undoDelete(transactionId: Long) {
        val deleted = deletedUndoCache.remove(transactionId) ?: return
        viewModelScope.launch {
            runCatching {
                transactionRepository.upsertTransaction(deleted)
            }.onSuccess {
                _effects.tryEmit(LedgerEffect.ShowMessage("Restored transaction"))
            }.onFailure { err ->
                _effects.tryEmit(LedgerEffect.ShowMessage(err.message ?: "Could not restore transaction"))
            }
        }
    }

    fun onEvent(event: LedgerUiEvent) {
        when (event) {
            LedgerUiEvent.PreviousMonth -> filterState.update {
                it.copy(selectedMonth = it.selectedMonth.minusMonths(1))
            }
            LedgerUiEvent.NextMonth -> filterState.update {
                it.copy(selectedMonth = it.selectedMonth.plusMonths(1))
            }
            LedgerUiEvent.ToggleSearch -> filterState.update { state ->
                val nextExpanded = !state.isSearchExpanded
                state.copy(
                    isSearchExpanded = nextExpanded,
                    searchQuery = if (nextExpanded) state.searchQuery else ""
                )
            }
            is LedgerUiEvent.UpdateSearchQuery -> filterState.update {
                it.copy(searchQuery = event.query)
            }
            is LedgerUiEvent.SelectTypeFilter -> filterState.update {
                it.copy(selectedTypeFilter = if (it.selectedTypeFilter == event.type) null else event.type)
            }
            LedgerUiEvent.ToggleTagsPanel -> filterState.update {
                it.copy(isTagsExpanded = !it.isTagsExpanded)
            }
            is LedgerUiEvent.SelectTagFilter -> filterState.update {
                it.copy(selectedTagId = if (it.selectedTagId == event.tagId) null else event.tagId)
            }
            LedgerUiEvent.ToggleHasReceipt -> filterState.update {
                it.copy(hasReceiptOnly = !it.hasReceiptOnly)
            }
            is LedgerUiEvent.SelectCategoryFilter -> selectCategoryFilter(event.categoryId)
            LedgerUiEvent.ClearAllFilters -> filterState.update {
                it.copy(
                    searchQuery = "",
                    selectedTypeFilter = null,
                    selectedTagId = null,
                    hasReceiptOnly = false,
                    selectedCategoryId = null
                )
            }
            is LedgerUiEvent.InspectTransaction -> filterState.update {
                it.copy(inspectingTransactionId = event.item.transaction.id)
            }
            LedgerUiEvent.DismissInspect -> filterState.update {
                it.copy(inspectingTransactionId = null)
            }
            is LedgerUiEvent.EditTransaction -> {
                filterState.update { it.copy(inspectingTransactionId = null) }
                _effects.tryEmit(LedgerEffect.OpenEdit(event.transaction))
            }
            is LedgerUiEvent.DeleteTransaction -> deleteTransaction(event.transaction)
            is LedgerUiEvent.UndoDelete -> undoDelete(event.transactionId)
            LedgerUiEvent.OpenAddTransaction -> _effects.tryEmit(LedgerEffect.OpenAdd)
            LedgerUiEvent.OpenRecurringRules -> _effects.tryEmit(LedgerEffect.OpenRecurringRules)
            LedgerUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun deleteTransaction(tx: TransactionModel) {
        filterState.update { it.copy(inspectingTransactionId = null) }
        deletedUndoCache[tx.id] = tx
        viewModelScope.launch {
            runCatching {
                transactionRepository.deleteTransaction(tx.id)
            }.onSuccess {
                val label = tx.merchant.ifBlank { tx.type.label }
                _effects.tryEmit(
                    LedgerEffect.ShowMessage(
                        message = "Deleted $label",
                        undoTransactionId = tx.id
                    )
                )
            }.onFailure { err ->
                deletedUndoCache.remove(tx.id)
                _effects.tryEmit(LedgerEffect.ShowMessage(err.message ?: "Failed to delete transaction"))
            }
        }
    }

    private fun buildSuccessState(repo: RepoData, filters: FilterState): LedgerUiState.Success {
        val monthRange = CalendarUtils.monthEpochDayRange(filters.selectedMonth)
        val walletsById = repo.wallets.associateBy { it.wallet.id }
        val categoriesById = repo.categories.associateBy { it.id }

        val monthTxs = repo.transactions.filter { it.epochDay in monthRange }
        val monthCashflow = CashflowAggregator.summarizeCycle(
            cycleKey = "%04d-%02d".format(filters.selectedMonth.year, filters.selectedMonth.monthValue),
            transactions = monthTxs,
            cycleRange = monthRange
        )

        val query = filters.searchQuery.trim().lowercase(Locale.getDefault())

        val mappedItems = monthTxs
            .asSequence()
            .filter { tx ->
                filters.selectedTypeFilter == null || tx.type == filters.selectedTypeFilter
            }
            .filter { tx ->
                filters.selectedTagId == null || tx.tags.any { it.id == filters.selectedTagId }
            }
            .filter { tx ->
                !filters.hasReceiptOnly || !tx.receiptPhotoPath.isNullOrBlank()
            }
            .filter { tx ->
                val catFilter = filters.selectedCategoryId ?: return@filter true
                tx.categoryId == catFilter || tx.splits.any { it.categoryId == catFilter }
            }
            .map { tx ->
                mapTransactionToUi(tx, walletsById, categoriesById)
            }
            .filter { item ->
                if (query.isEmpty()) {
                    true
                } else {
                    item.title.lowercase(Locale.getDefault()).contains(query) ||
                        item.subtitle.lowercase(Locale.getDefault()).contains(query) ||
                        item.categoryName.lowercase(Locale.getDefault()).contains(query) ||
                        item.walletName.lowercase(Locale.getDefault()).contains(query) ||
                        item.transaction.notes.lowercase(Locale.getDefault()).contains(query) ||
                        item.transaction.tags.any { it.name.lowercase(Locale.getDefault()).contains(query) }
                }
            }
            .sortedWith(
                compareByDescending<TransactionItemUi> { it.transaction.epochDay }
                    .thenByDescending { it.transaction.timestampMillis }
                    .thenByDescending { it.transaction.id }
            )
            .toList()

        val today = CalendarUtils.todayEpochDay()
        val dayGroups = mappedItems
            .groupBy { it.transaction.epochDay }
            .entries
            .sortedByDescending { it.key }
            .map { (epochDay, items) ->
                val dailyNet = items.sumOf { item ->
                    when (item.transaction.type) {
                        TransactionType.INCOME,
                        TransactionType.REFUND -> item.transaction.amountMinor
                        TransactionType.EXPENSE -> -item.transaction.amountMinor
                        TransactionType.ADJUSTMENT -> item.transaction.amountMinor
                        TransactionType.TRANSFER -> 0L
                    }
                }
                LedgerDayGroup(
                    epochDay = epochDay,
                    headerLabel = formatDayGroupHeader(epochDay, today),
                    dailyNetMinor = dailyNet,
                    items = items
                )
            }

        val inspectingItem = filters.inspectingTransactionId?.let { id ->
            mappedItems.firstOrNull { it.transaction.id == id }
                ?: repo.transactions.firstOrNull { it.id == id }?.let {
                    mapTransactionToUi(it, walletsById, categoriesById)
                }
        }

        val selectedCategoryName = filters.selectedCategoryId?.let { cid ->
            categoriesById[cid]?.name ?: "Category"
        }

        return LedgerUiState.Success(
            selectedMonth = filters.selectedMonth,
            monthLabel = filters.selectedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy")),
            currencyCode = repo.settings.currencyCode,
            privacyMasked = repo.settings.hideAmountsPrivacyMode,
            isSearchExpanded = filters.isSearchExpanded,
            searchQuery = filters.searchQuery,
            selectedTypeFilter = filters.selectedTypeFilter,
            isTagsExpanded = filters.isTagsExpanded,
            selectedTagId = filters.selectedTagId,
            hasReceiptOnly = filters.hasReceiptOnly,
            selectedCategoryId = filters.selectedCategoryId,
            selectedCategoryName = selectedCategoryName,
            availableTags = repo.tags,
            categoriesById = categoriesById,
            monthlyCashflow = monthCashflow,
            dayGroups = dayGroups,
            totalMatchingCount = mappedItems.size,
            recurringRulesCount = repo.recurringRules.size,
            pendingRecurringCount = repo.pendingRecurringCount,
            inspectingTransaction = inspectingItem
        )
    }

    companion object {
        internal fun mapTransactionToUi(
            tx: TransactionModel,
            walletsById: Map<Long, WalletWithBalance>,
            categoriesById: Map<Long, CategoryModel>
        ): TransactionItemUi {
            val walletName = walletsById[tx.walletId]?.wallet?.name ?: "Wallet"
            val toWalletName = tx.toWalletId?.let { walletsById[it]?.wallet?.name }
            val primaryCat = tx.categoryId?.let { categoriesById[it] }

            val categoryName = when {
                tx.type == TransactionType.TRANSFER -> "Transfer"
                tx.type == TransactionType.ADJUSTMENT -> "Adjustment"
                tx.splits.size >= 2 -> "Split (${tx.splits.size} categories)"
                primaryCat != null -> primaryCat.name
                else -> tx.type.label
            }

            val categoryColorHex = when {
                tx.type == TransactionType.TRANSFER -> "#1D4ED8"
                tx.type == TransactionType.ADJUSTMENT -> "#64748B"
                tx.type == TransactionType.REFUND -> "#15803D"
                primaryCat != null -> primaryCat.colorHex
                tx.type == TransactionType.INCOME -> "#15803D"
                else -> "#006C51"
            }

            val categoryIconKey = when {
                tx.type == TransactionType.TRANSFER -> "swap_horiz"
                tx.type == TransactionType.ADJUSTMENT -> "tune"
                tx.type == TransactionType.REFUND -> "replay"
                primaryCat != null -> primaryCat.iconKey
                tx.type == TransactionType.INCOME -> "work"
                else -> "receipt"
            }

            val title = when {
                tx.merchant.isNotBlank() -> tx.merchant
                tx.type == TransactionType.TRANSFER && toWalletName != null -> "$walletName → $toWalletName"
                else -> categoryName
            }

            val subtitle = buildString {
                if (tx.type == TransactionType.TRANSFER && toWalletName != null) {
                    append("$walletName → $toWalletName")
                } else {
                    append(walletName)
                    if (tx.merchant.isNotBlank()) {
                        append(" • $categoryName")
                    }
                }
                if (tx.splits.size >= 2) {
                    append(" • Split")
                }
                if (!tx.receiptPhotoPath.isNullOrBlank()) {
                    append(" • Receipt")
                }
            }

            val splitLabels = tx.splits.map { split ->
                val catName = categoriesById[split.categoryId]?.name ?: "Category"
                catName
            }

            return TransactionItemUi(
                transaction = tx,
                title = title,
                subtitle = subtitle,
                categoryName = categoryName,
                categoryColorHex = categoryColorHex,
                categoryIconKey = categoryIconKey,
                walletName = walletName,
                toWalletName = toWalletName,
                splitLabels = splitLabels
            )
        }

        private fun formatDayGroupHeader(epochDay: Long, todayEpochDay: Long): String {
            val date = LocalDate.ofEpochDay(epochDay)
            val dateText = date.format(DateTimeFormatter.ofPattern("MMM d")).uppercase(Locale.getDefault())
            return when (epochDay) {
                todayEpochDay -> "TODAY • $dateText"
                todayEpochDay - 1L -> "YESTERDAY • $dateText"
                else -> {
                    val dow = date.format(DateTimeFormatter.ofPattern("EEE")).uppercase(Locale.getDefault())
                    "$dow • $dateText"
                }
            }
        }
    }
}
