package com.improvement.moneytracker.feature.quickadd.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.ReceiptAnalysisResult
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionSplitModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
import javax.inject.Inject

@HiltViewModel
class ReceiptScanViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private data class DraftState(
        val selectedWalletId: Long? = null,
        val photoPath: String? = null,
        val isAnalyzing: Boolean = false,
        val analysisSource: AnalysisSource = AnalysisSource.MANUAL,
        val confidenceNote: String = "",
        val errorMessage: String? = null,
        val merchant: String = "",
        val totalText: String = "",
        val lineItems: List<ReceiptScanItemUi> = emptyList(),
        val epochDay: Long = CalendarUtils.todayEpochDay(),
        val isSaving: Boolean = false,
        val validationError: String? = null
    )

    private data class RepoData(
        val wallets: List<WalletWithBalance>,
        val categories: List<CategoryModel>,
        val settings: MoneySettingsSnapshot
    )

    private val draftState = MutableStateFlow(DraftState())
    private val retryTrigger = MutableStateFlow(0)
    private var analysisJob: Job? = null
    private var savedPhotoPath: String? = null

    private val _effects = MutableSharedFlow<ReceiptScanEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<ReceiptScanEffect> = _effects.asSharedFlow()

    private val repoFlow = combine(
        walletRepository.observeWalletsWithBalance(),
        transactionRepository.observeCategories(),
        settingsRepository.settingsFlow
    ) { wallets, categories, settings ->
        RepoData(
            wallets = wallets,
            categories = categories.filter { it.type == CategoryType.EXPENSE },
            settings = settings
        )
    }

    val uiState: StateFlow<ReceiptScanUiState> = combine(
        repoFlow,
        draftState,
        retryTrigger
    ) { repo, draft, _ ->
        buildSuccessState(repo, draft) as ReceiptScanUiState
    }.catch { throwable ->
        emit(ReceiptScanUiState.Error(throwable.message ?: "Unable to open receipt scanner."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReceiptScanUiState.Loading
    )

    fun resetDraft() {
        analysisJob?.cancel()
        val oldUnsaved = draftState.value.photoPath?.takeIf { it != savedPhotoPath }
        savedPhotoPath = null
        draftState.value = DraftState()
        if (!oldUnsaved.isNullOrBlank()) {
            viewModelScope.launch {
                runCatching { transactionRepository.deleteOrphanReceiptPhoto(oldUnsaved) }
            }
        }
    }

    fun createTempCaptureUri(): Uri = transactionRepository.createTempReceiptCaptureUri()

    fun onPhotoCaptured(uri: Uri) {
        ingestUri(uri)
    }

    fun onGalleryPicked(uri: Uri) {
        ingestUri(uri)
    }

    private fun ingestUri(uri: Uri) {
        analysisJob?.cancel()
        val previousPath = draftState.value.photoPath?.takeIf { it != savedPhotoPath }
        analysisJob = viewModelScope.launch {
            draftState.update {
                it.copy(
                    isAnalyzing = true,
                    errorMessage = null,
                    validationError = null
                )
            }
            val persistedPath = runCatching { transactionRepository.persistReceiptPhoto(uri) }.getOrNull()
            if (persistedPath.isNullOrBlank()) {
                draftState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Could not save receipt photo. Try another photo or enter details manually."
                    )
                }
                return@launch
            }
            if (!previousPath.isNullOrBlank() && previousPath != persistedPath) {
                runCatching { transactionRepository.deleteOrphanReceiptPhoto(previousPath) }
            }
            draftState.update { it.copy(photoPath = persistedPath) }
            runAnalysis(persistedPath)
        }
    }

    private suspend fun runAnalysis(photoPath: String) {
        draftState.update { it.copy(isAnalyzing = true, errorMessage = null) }
        val result = runCatching { transactionRepository.analyzeReceiptPhoto(photoPath) }
            .getOrElse { err ->
                ReceiptAnalysisResult(
                    merchant = "",
                    totalAmountMinor = 0L,
                    source = AnalysisSource.MANUAL,
                    errorMessage = err.message ?: "Receipt analysis failed."
                )
            }

        val currentCategories = (uiState.value as? ReceiptScanUiState.Success)?.expenseCategories.orEmpty()
        val fallbackCategory = matchCategory(result.suggestedCategoryName, currentCategories)

        val mappedItems = result.lineItems.mapIndexed { idx, item ->
            val matched = matchCategory(item.suggestedCategoryName, currentCategories) ?: fallbackCategory
            ReceiptScanItemUi(
                index = idx,
                name = item.name,
                quantity = item.quantity,
                amountMinor = item.amountMinor,
                categoryId = matched?.id,
                categoryName = matched?.name ?: item.suggestedCategoryName.ifBlank { "Uncategorized" },
                isChecked = item.isChecked
            )
        }

        val initialTotalMinor = if (mappedItems.isNotEmpty()) {
            mappedItems.filter { it.isChecked }.sumOf { it.amountMinor }
        } else {
            result.totalAmountMinor
        }

        val parsedEpochDay = result.dateIso
            ?.let { raw -> runCatching { LocalDate.parse(raw).toEpochDay() }.getOrNull() }
            ?: CalendarUtils.todayEpochDay()

        draftState.update { draft ->
            draft.copy(
                isAnalyzing = false,
                analysisSource = result.source,
                confidenceNote = result.confidenceNote,
                errorMessage = result.errorMessage,
                merchant = result.merchant,
                totalText = if (initialTotalMinor > 0L) {
                    ExpressionEvaluator.formatMinorAsInput(initialTotalMinor)
                } else {
                    ""
                },
                lineItems = mappedItems,
                epochDay = parsedEpochDay,
                validationError = null
            )
        }
    }

    fun onEvent(event: ReceiptScanUiEvent) {
        when (event) {
            ReceiptScanUiEvent.RetryAnalysis -> {
                val path = draftState.value.photoPath ?: return
                analysisJob?.cancel()
                analysisJob = viewModelScope.launch { runAnalysis(path) }
            }

            is ReceiptScanUiEvent.ToggleLineItem -> {
                draftState.update { draft ->
                    val updated = draft.lineItems.map { item ->
                        if (item.index == event.index) item.copy(isChecked = !item.isChecked) else item
                    }
                    val sumMinor = updated.filter { it.isChecked }.sumOf { it.amountMinor }
                    draft.copy(
                        lineItems = updated,
                        totalText = ExpressionEvaluator.formatMinorAsInput(sumMinor),
                        validationError = null
                    )
                }
            }

            is ReceiptScanUiEvent.CycleItemCategory -> {
                val categories = (uiState.value as? ReceiptScanUiState.Success)?.expenseCategories.orEmpty()
                if (categories.isEmpty()) return
                draftState.update { draft ->
                    val updated = draft.lineItems.map { item ->
                        if (item.index != event.index) {
                            item
                        } else {
                            val currentIdx = categories.indexOfFirst { it.id == item.categoryId }
                            val nextCat = categories[(currentIdx + 1) % categories.size]
                            item.copy(categoryId = nextCat.id, categoryName = nextCat.name)
                        }
                    }
                    draft.copy(lineItems = updated)
                }
            }

            is ReceiptScanUiEvent.SelectWallet -> draftState.update {
                it.copy(selectedWalletId = event.walletId, validationError = null)
            }

            is ReceiptScanUiEvent.UpdateMerchant -> draftState.update {
                it.copy(merchant = event.value, validationError = null)
            }

            is ReceiptScanUiEvent.UpdateTotalText -> draftState.update {
                it.copy(totalText = event.value, validationError = null)
            }

            ReceiptScanUiEvent.SaveSplitExpense -> saveSplitExpense()

            ReceiptScanUiEvent.Cancel -> {
                resetDraft()
                _effects.tryEmit(ReceiptScanEffect.Dismissed)
            }

            ReceiptScanUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun saveSplitExpense() {
        val current = uiState.value as? ReceiptScanUiState.Success ?: return
        if (current.isSaving) return

        val amountMinor = current.evaluatedTotalMinor
        if (amountMinor <= 0L) {
            draftState.update { it.copy(validationError = "Enter or select a total greater than 0") }
            return
        }

        val walletId = current.selectedWalletId
        if (walletId == null) {
            draftState.update { it.copy(validationError = "Select a wallet") }
            return
        }

        val defaultCategoryId = current.expenseCategories.firstOrNull()?.id
        val checkedItems = current.lineItems.filter { it.isChecked && it.amountMinor > 0L }
        val splits = buildConsistentSplits(
            checkedItems = checkedItems,
            totalAmountMinor = amountMinor,
            fallbackCategoryId = defaultCategoryId
        )

        val primaryCategoryId = splits.firstOrNull()?.categoryId ?: defaultCategoryId
        val merchantClean = current.merchant.trim().ifBlank { "Receipt Expense" }

        draftState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            runCatching {
                val tx = TransactionModel(
                    type = TransactionType.EXPENSE,
                    amountMinor = amountMinor,
                    walletId = walletId,
                    categoryId = primaryCategoryId,
                    epochDay = current.epochDay,
                    timestampMillis = System.currentTimeMillis(),
                    merchant = merchantClean,
                    notes = if (checkedItems.isNotEmpty() && splits.isEmpty()) {
                        checkedItems.joinToString(", ") { it.name }
                    } else {
                        ""
                    },
                    receiptPhotoPath = current.photoPath,
                    analysisSource = current.analysisSource,
                    splits = splits
                )
                transactionRepository.upsertTransaction(tx)
            }.onSuccess {
                savedPhotoPath = current.photoPath
                draftState.update { it.copy(isSaving = false) }
                val formatted = CurrencyFormatter.formatMoney(amountMinor, current.currencyCode)
                _effects.tryEmit(ReceiptScanEffect.Saved("Saved receipt $formatted"))
            }.onFailure { err ->
                draftState.update {
                    it.copy(
                        isSaving = false,
                        validationError = err.message ?: "Could not save receipt expense."
                    )
                }
                _effects.tryEmit(ReceiptScanEffect.ShowError(err.message ?: "Could not save receipt expense."))
            }
        }
    }

    private fun buildConsistentSplits(
        checkedItems: List<ReceiptScanItemUi>,
        totalAmountMinor: Long,
        fallbackCategoryId: Long?
    ): List<TransactionSplitModel> {
        if (checkedItems.isEmpty() || fallbackCategoryId == null) return emptyList()
        val rawSplits = checkedItems.map { item ->
            TransactionSplitModel(
                categoryId = item.categoryId ?: fallbackCategoryId,
                amountMinor = item.amountMinor,
                memo = item.name
            )
        }.toMutableList()

        val itemsSum = rawSplits.sumOf { it.amountMinor }
        val delta = totalAmountMinor - itemsSum
        if (delta != 0L) {
            val lastIdx = rawSplits.lastIndex
            val adjustedLast = rawSplits[lastIdx].amountMinor + delta
            if (adjustedLast > 0L) {
                rawSplits[lastIdx] = rawSplits[lastIdx].copy(amountMinor = adjustedLast)
            } else {
                // Proportional fallback so splits strictly sum to totalAmountMinor
                var remaining = totalAmountMinor
                val safeSum = itemsSum.coerceAtLeast(1L)
                for (i in rawSplits.indices) {
                    val amt = if (i == rawSplits.lastIndex) {
                        remaining.coerceAtLeast(0L)
                    } else {
                        ((rawSplits[i].amountMinor.toDouble() / safeSum.toDouble()) * totalAmountMinor)
                            .toLong()
                            .coerceIn(0L, remaining)
                    }
                    rawSplits[i] = rawSplits[i].copy(amountMinor = amt)
                    remaining -= amt
                }
            }
        }
        return rawSplits.filter { it.amountMinor > 0L }
    }

    private fun buildSuccessState(repo: RepoData, draft: DraftState): ReceiptScanUiState.Success {
        val selectedWalletId = draft.selectedWalletId
            ?.takeIf { id -> repo.wallets.any { it.wallet.id == id } }
            ?: repo.wallets.firstOrNull()?.wallet?.id

        val resolvedItems = draft.lineItems.map { item ->
            val cat = repo.categories.firstOrNull { it.id == item.categoryId }
                ?: matchCategory(item.categoryName, repo.categories)
                ?: repo.categories.firstOrNull()
            if (cat != null && item.categoryId == null) {
                item.copy(categoryId = cat.id, categoryName = cat.name)
            } else {
                item
            }
        }

        val evaluatedTotal = ExpressionEvaluator.evaluatePositiveMinorOrZero(draft.totalText)

        return ReceiptScanUiState.Success(
            currencyCode = repo.settings.currencyCode,
            wallets = repo.wallets,
            expenseCategories = repo.categories,
            selectedWalletId = selectedWalletId,
            photoPath = draft.photoPath,
            isAnalyzing = draft.isAnalyzing,
            analysisSource = draft.analysisSource,
            confidenceNote = draft.confidenceNote,
            errorMessage = draft.errorMessage,
            merchant = draft.merchant,
            totalText = draft.totalText,
            evaluatedTotalMinor = evaluatedTotal,
            lineItems = resolvedItems,
            epochDay = draft.epochDay,
            isSaving = draft.isSaving,
            validationError = draft.validationError
        )
    }

    private fun matchCategory(hint: String, categories: List<CategoryModel>): CategoryModel? {
        val clean = hint.trim().lowercase()
        if (clean.isEmpty() || categories.isEmpty()) return null
        return categories.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: categories.firstOrNull {
                it.name.lowercase().contains(clean) || clean.contains(it.name.lowercase())
            }
    }
}
