package com.improvement.moneytracker.feature.quickadd.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionSplitModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.catalog.PhFinanceCatalog
import com.improvement.moneytracker.data.catalog.PhQuickTemplate
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.components.CurrencyFormatter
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

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val budgetBillRepository: BudgetBillRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private data class DraftState(
        val isEditing: Boolean = false,
        val editingTransactionId: Long? = null,
        val billId: Long? = null,
        val type: TransactionType = TransactionType.EXPENSE,
        val expression: String = "",
        val selectedWalletId: Long? = null,
        val selectedToWalletId: Long? = null,
        val selectedCategoryId: Long? = null,
        val isSplit7030Enabled: Boolean = false,
        val secondaryCategoryId: Long? = null,
        val selectedTagIds: Set<Long> = emptySet(),
        val merchant: String = "",
        val note: String = "",
        val epochDay: Long = CalendarUtils.todayEpochDay(),
        val isSaving: Boolean = false,
        val validationError: String? = null,
        val existingReceiptPhotoPath: String? = null,
        val existingIsFavorite: Boolean = false,
        val existingAnalysisSource: AnalysisSource = AnalysisSource.MANUAL
    )

    private data class RepoData(
        val wallets: List<WalletWithBalance>,
        val categories: List<CategoryModel>,
        val tags: List<TagModel>,
        val settings: MoneySettingsSnapshot
    )

    private val draftState = MutableStateFlow(DraftState())
    private val retryTrigger = MutableStateFlow(0)

    private val _effects = MutableSharedFlow<QuickAddEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<QuickAddEffect> = _effects.asSharedFlow()

    private val repoFlow = combine(
        walletRepository.observeWalletsWithBalance(),
        transactionRepository.observeCategories(),
        transactionRepository.observeTags(),
        settingsRepository.settingsFlow
    ) { wallets, categories, tags, settings ->
        RepoData(
            wallets = wallets,
            categories = categories,
            tags = tags,
            settings = settings
        )
    }

    val uiState: StateFlow<QuickAddUiState> = combine(
        repoFlow,
        draftState,
        retryTrigger
    ) { repo, draft, _ ->
        buildSuccessState(repo, draft) as QuickAddUiState
    }.catch { throwable ->
        emit(QuickAddUiState.Error(throwable.message ?: "Unable to load quick entry."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuickAddUiState.Loading
    )

    fun initWithPrefill(prefill: QuickAddPrefill) {
        val initialExpr = prefill.amountMinor
            ?.takeIf { it > 0L }
            ?.let { ExpressionEvaluator.formatMinorAsInput(it) }
            ?: ""

        draftState.value = DraftState(
            isEditing = prefill.transactionId != null,
            editingTransactionId = prefill.transactionId,
            billId = prefill.billId,
            type = prefill.type,
            expression = initialExpr,
            selectedWalletId = prefill.walletId,
            selectedToWalletId = prefill.toWalletId,
            selectedCategoryId = prefill.categoryId,
            merchant = prefill.merchant,
            note = prefill.note,
            epochDay = prefill.epochDay ?: CalendarUtils.todayEpochDay()
        )

        val txId = prefill.transactionId ?: return
        viewModelScope.launch {
            val existing = runCatching { transactionRepository.getTransactionById(txId) }.getOrNull()
                ?: return@launch
            val splits = existing.splits
            val hasTwoSplits = splits.size >= 2
            draftState.update { current ->
                if (current.editingTransactionId != txId) {
                    current
                } else {
                    current.copy(
                        isEditing = true,
                        type = existing.type,
                        expression = ExpressionEvaluator.formatMinorAsInput(existing.amountMinor),
                        selectedWalletId = existing.walletId,
                        selectedToWalletId = existing.toWalletId,
                        selectedCategoryId = if (hasTwoSplits) splits[0].categoryId else existing.categoryId,
                        isSplit7030Enabled = hasTwoSplits,
                        secondaryCategoryId = if (hasTwoSplits) splits[1].categoryId else null,
                        selectedTagIds = existing.tags.map { it.id }.toSet(),
                        merchant = existing.merchant,
                        note = existing.notes,
                        epochDay = existing.epochDay,
                        billId = existing.billId,
                        existingReceiptPhotoPath = existing.receiptPhotoPath,
                        existingIsFavorite = existing.isFavorite,
                        existingAnalysisSource = existing.analysisSource,
                        validationError = null
                    )
                }
            }
        }
    }

    fun onEvent(event: QuickAddUiEvent) {
        when (event) {
            is QuickAddUiEvent.SelectType -> {
                draftState.update { draft ->
                    draft.copy(
                        type = event.type,
                        selectedCategoryId = null,
                        isSplit7030Enabled = if (event.type == TransactionType.EXPENSE) draft.isSplit7030Enabled else false,
                        validationError = null
                    )
                }
            }

            is QuickAddUiEvent.KeypadKey -> handleKeypadKey(event.key)
            is QuickAddUiEvent.QuickIncrement -> handleQuickIncrement(event.deltaMinor)
            is QuickAddUiEvent.ApplyQuickTemplate -> applyTemplate(event.template)
            is QuickAddUiEvent.SelectWallet -> draftState.update {
                it.copy(selectedWalletId = event.walletId, validationError = null)
            }
            is QuickAddUiEvent.SelectToWallet -> draftState.update {
                it.copy(selectedToWalletId = event.walletId, validationError = null)
            }
            is QuickAddUiEvent.SelectCategory -> draftState.update {
                it.copy(selectedCategoryId = event.categoryId, validationError = null)
            }
            is QuickAddUiEvent.ToggleSplit7030 -> draftState.update {
                it.copy(isSplit7030Enabled = event.enabled, validationError = null)
            }
            is QuickAddUiEvent.SelectSecondaryCategory -> draftState.update {
                it.copy(secondaryCategoryId = event.categoryId, validationError = null)
            }
            is QuickAddUiEvent.ToggleTag -> draftState.update { draft ->
                val updated = if (event.tagId in draft.selectedTagIds) {
                    draft.selectedTagIds - event.tagId
                } else {
                    draft.selectedTagIds + event.tagId
                }
                draft.copy(selectedTagIds = updated)
            }
            is QuickAddUiEvent.UpdateMerchant -> draftState.update {
                it.copy(merchant = event.value, validationError = null)
            }
            is QuickAddUiEvent.UpdateNote -> draftState.update {
                it.copy(note = event.value, validationError = null)
            }
            is QuickAddUiEvent.SelectDate -> draftState.update {
                it.copy(epochDay = event.epochDay, validationError = null)
            }
            QuickAddUiEvent.Save -> saveTransaction()
            QuickAddUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun handleKeypadKey(key: String) {
        draftState.update { draft ->
            val current = draft.expression
            val next = when (key) {
                "CLEAR" -> ""
                "BACKSPACE" -> if (current.isNotEmpty()) current.dropLast(1) else ""
                "+", "-" -> {
                    val op = key[0]
                    when {
                        current.isEmpty() -> current
                        current.last() == '+' || current.last() == '-' -> current.dropLast(1) + op
                        current.last() == '.' -> current.dropLast(1) + op
                        else -> current + op
                    }
                }
                "." -> {
                    val token = currentToken(current)
                    when {
                        token.contains('.') -> current
                        token.isEmpty() -> "${current}0."
                        else -> "$current."
                    }
                }
                "00" -> {
                    val token = currentToken(current)
                    when {
                        token.isEmpty() || token == "0" -> if (token.isEmpty()) "${current}0" else current
                        hasTwoDecimalPlaces(token) -> current
                        else -> {
                            val decimalIdx = token.indexOf('.')
                            if (decimalIdx >= 0 && token.length - decimalIdx == 2) {
                                "${current}0"
                            } else {
                                "${current}00"
                            }
                        }
                    }
                }
                else -> {
                    val digit = key.singleOrNull()?.takeIf { it in '0'..'9' } ?: return@update draft
                    val token = currentToken(current)
                    when {
                        hasTwoDecimalPlaces(token) -> current
                        token == "0" -> current.dropLast(1) + digit
                        current.length >= 24 -> current
                        else -> current + digit
                    }
                }
            }
            draft.copy(expression = next, validationError = null)
        }
    }

    private fun handleQuickIncrement(deltaMinor: Long) {
        draftState.update { draft ->
            val currentMinor = ExpressionEvaluator.evaluatePositiveMinorOrZero(draft.expression)
            val updatedMinor = (currentMinor + deltaMinor).coerceAtLeast(0L)
            draft.copy(
                expression = ExpressionEvaluator.formatMinorAsInput(updatedMinor),
                validationError = null
            )
        }
    }

    private fun applyTemplate(template: PhQuickTemplate) {
        val currentSuccess = uiState.value as? QuickAddUiState.Success
        val matchedWalletId = currentSuccess?.wallets
            ?.firstOrNull { it.wallet.name.contains(template.walletNameHint, ignoreCase = true) }
            ?.wallet?.id
        val matchedCategoryId = currentSuccess?.categories
            ?.firstOrNull { it.name.contains(template.categoryNameHint, ignoreCase = true) }
            ?.id

        draftState.update { draft ->
            draft.copy(
                type = template.type,
                expression = ExpressionEvaluator.formatMinorAsInput(template.amountMinor),
                selectedWalletId = matchedWalletId ?: draft.selectedWalletId,
                selectedCategoryId = matchedCategoryId ?: draft.selectedCategoryId,
                merchant = template.title,
                validationError = null
            )
        }
    }

    private fun saveTransaction() {
        val currentState = uiState.value as? QuickAddUiState.Success ?: return
        if (currentState.isSaving) return

        val amountMinor = currentState.evaluatedAmountMinor
        if (amountMinor <= 0L) {
            draftState.update { it.copy(validationError = "Enter an amount greater than 0") }
            return
        }

        val walletId = currentState.selectedWalletId
        if (walletId == null) {
            draftState.update { it.copy(validationError = "Select a wallet") }
            return
        }

        val type = currentState.type
        if (type == TransactionType.TRANSFER) {
            val toWalletId = currentState.selectedToWalletId
            if (toWalletId == null || toWalletId == walletId) {
                draftState.update { it.copy(validationError = "Choose a different destination wallet") }
                return
            }
        }

        val splits = if (type == TransactionType.EXPENSE && currentState.isSplit7030Enabled) {
            val primaryCat = currentState.selectedCategoryId
            val secondaryCat = currentState.secondaryCategoryId
            if (primaryCat == null || secondaryCat == null || primaryCat == secondaryCat) {
                draftState.update { it.copy(validationError = "Pick 2 different categories for 70/30 split") }
                return
            }
            val primaryMinor = (amountMinor * 70L) / 100L
            val secondaryMinor = amountMinor - primaryMinor
            listOf(
                TransactionSplitModel(
                    transactionId = currentState.editingTransactionId ?: 0L,
                    categoryId = primaryCat,
                    amountMinor = primaryMinor,
                    memo = "70%"
                ),
                TransactionSplitModel(
                    transactionId = currentState.editingTransactionId ?: 0L,
                    categoryId = secondaryCat,
                    amountMinor = secondaryMinor,
                    memo = "30%"
                )
            )
        } else {
            emptyList()
        }

        val categoryId = if (type == TransactionType.TRANSFER || type == TransactionType.ADJUSTMENT) {
            null
        } else {
            val chosen = currentState.selectedCategoryId
            if (chosen == null) {
                draftState.update { it.copy(validationError = "Select a category") }
                return
            }
            chosen
        }

        val selectedTags = currentState.tags.filter { it.id in currentState.selectedTagIds }
        val cleanMerchant = currentState.merchant.trim()
        val cleanNote = currentState.note.trim()

        draftState.update { it.copy(isSaving = true, validationError = null) }

        viewModelScope.launch {
            runCatching {
                val billId = currentState.billId
                val baseTx = TransactionModel(
                    id = currentState.editingTransactionId ?: 0L,
                    type = type,
                    amountMinor = amountMinor,
                    walletId = walletId,
                    toWalletId = if (type == TransactionType.TRANSFER) currentState.selectedToWalletId else null,
                    categoryId = categoryId,
                    epochDay = currentState.epochDay,
                    timestampMillis = System.currentTimeMillis(),
                    merchant = cleanMerchant,
                    notes = cleanNote,
                    receiptPhotoPath = currentState.existingReceiptPhotoPath,
                    analysisSource = currentState.existingAnalysisSource,
                    billId = billId,
                    isFavorite = currentState.existingIsFavorite,
                    splits = splits,
                    tags = selectedTags
                )
                if (billId != null && !currentState.isEditing) {
                    val paidTxId = budgetBillRepository.markBillPaid(
                        billId = billId,
                        walletIdOverride = walletId,
                        amountMinorOverride = amountMinor,
                        epochDay = currentState.epochDay
                    )
                    if (paidTxId != null && (splits.isNotEmpty() || selectedTags.isNotEmpty() || cleanMerchant.isNotBlank() || cleanNote.isNotBlank())) {
                        transactionRepository.upsertTransaction(baseTx.copy(id = paidTxId))
                    }
                } else {
                    transactionRepository.upsertTransaction(baseTx)
                }
            }.onSuccess {
                draftState.update { it.copy(isSaving = false) }
                val verb = if (currentState.isEditing) "Updated" else "Saved"
                val formatted = CurrencyFormatter.formatMoney(amountMinor, currentState.currencyCode)
                _effects.tryEmit(QuickAddEffect.Saved("$verb $formatted"))
            }.onFailure { err ->
                draftState.update {
                    it.copy(
                        isSaving = false,
                        validationError = err.message ?: "Could not save transaction."
                    )
                }
                _effects.tryEmit(QuickAddEffect.Error(err.message ?: "Could not save transaction."))
            }
        }
    }

    private fun buildSuccessState(repo: RepoData, draft: DraftState): QuickAddUiState.Success {
        val defaultWalletId = draft.selectedWalletId
            ?.takeIf { id -> repo.wallets.any { it.wallet.id == id } }
            ?: repo.wallets.firstOrNull()?.wallet?.id

        val defaultToWalletId = if (draft.type == TransactionType.TRANSFER) {
            draft.selectedToWalletId
                ?.takeIf { id -> id != defaultWalletId && repo.wallets.any { it.wallet.id == id } }
                ?: repo.wallets.firstOrNull { it.wallet.id != defaultWalletId }?.wallet?.id
        } else {
            draft.selectedToWalletId
        }

        val matchingCategories = categoriesForType(repo.categories, draft.type)
        val defaultCategoryId = draft.selectedCategoryId
            ?.takeIf { id -> matchingCategories.any { it.id == id } }
            ?: matchingCategories.firstOrNull()?.id

        val defaultSecondaryCategoryId = if (draft.isSplit7030Enabled) {
            draft.secondaryCategoryId
                ?.takeIf { id -> id != defaultCategoryId && matchingCategories.any { it.id == id } }
                ?: matchingCategories.firstOrNull { it.id != defaultCategoryId }?.id
        } else {
            draft.secondaryCategoryId
        }

        val expr = draft.expression
        val evaluated = ExpressionEvaluator.evaluatePositiveMinorOrZero(expr)
        val hasOperator = expr.drop(1).any { it == '+' || it == '-' }
        val activeOp = expr.lastOrNull()?.takeIf { it == '+' || it == '-' }
            ?: expr.drop(1).lastOrNull { it == '+' || it == '-' }

        return QuickAddUiState.Success(
            isEditing = draft.isEditing,
            editingTransactionId = draft.editingTransactionId,
            billId = draft.billId,
            currencyCode = repo.settings.currencyCode,
            type = draft.type,
            expression = expr,
            evaluatedAmountMinor = evaluated,
            hasActiveOperator = hasOperator,
            activeOperator = activeOp,
            wallets = repo.wallets,
            selectedWalletId = defaultWalletId,
            selectedToWalletId = defaultToWalletId,
            categories = repo.categories,
            selectedCategoryId = defaultCategoryId,
            isSplit7030Enabled = draft.isSplit7030Enabled,
            secondaryCategoryId = defaultSecondaryCategoryId,
            tags = repo.tags,
            selectedTagIds = draft.selectedTagIds,
            merchant = draft.merchant,
            note = draft.note,
            epochDay = draft.epochDay,
            quickTemplates = PhFinanceCatalog.quickTemplates,
            isSaving = draft.isSaving,
            validationError = draft.validationError,
            existingReceiptPhotoPath = draft.existingReceiptPhotoPath,
            existingIsFavorite = draft.existingIsFavorite,
            existingAnalysisSource = draft.existingAnalysisSource
        )
    }

    private fun categoriesForType(
        categories: List<CategoryModel>,
        type: TransactionType
    ): List<CategoryModel> = when (type) {
        TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
        TransactionType.EXPENSE,
        TransactionType.REFUND -> categories.filter { it.type == CategoryType.EXPENSE }
        TransactionType.TRANSFER,
        TransactionType.ADJUSTMENT -> emptyList()
    }

    private fun currentToken(expression: String): String {
        val lastOp = maxOf(expression.lastIndexOf('+'), expression.lastIndexOf('-'))
        return if (lastOp >= 0) expression.substring(lastOp + 1) else expression
    }

    private fun hasTwoDecimalPlaces(token: String): Boolean {
        val dotIndex = token.indexOf('.')
        return dotIndex >= 0 && token.length - dotIndex > 2
    }
}
