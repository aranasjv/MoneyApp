package com.improvement.moneytracker.feature.quickadd.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.domain.WalletWithBalance

@Immutable
data class ReceiptScanItemUi(
    val index: Int,
    val name: String,
    val quantity: Int = 1,
    val amountMinor: Long,
    val categoryId: Long? = null,
    val categoryName: String = "Uncategorized",
    val isChecked: Boolean = true
)

@Immutable
sealed interface ReceiptScanUiState {
    data object Loading : ReceiptScanUiState

    @Immutable
    data class Success(
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val wallets: List<WalletWithBalance> = emptyList(),
        val expenseCategories: List<CategoryModel> = emptyList(),
        val selectedWalletId: Long? = null,
        val photoPath: String? = null,
        val isAnalyzing: Boolean = false,
        val analysisSource: AnalysisSource = AnalysisSource.MANUAL,
        val confidenceNote: String = "",
        val errorMessage: String? = null,
        val merchant: String = "",
        val totalText: String = "",
        val evaluatedTotalMinor: Long = 0L,
        val lineItems: List<ReceiptScanItemUi> = emptyList(),
        val epochDay: Long = 0L,
        val isSaving: Boolean = false,
        val validationError: String? = null
    ) : ReceiptScanUiState

    @Immutable
    data class Error(val message: String) : ReceiptScanUiState
}

@Immutable
sealed interface ReceiptScanUiEvent {
    data object RetryAnalysis : ReceiptScanUiEvent
    data class ToggleLineItem(val index: Int) : ReceiptScanUiEvent
    data class CycleItemCategory(val index: Int) : ReceiptScanUiEvent
    data class SelectWallet(val walletId: Long) : ReceiptScanUiEvent
    data class UpdateMerchant(val value: String) : ReceiptScanUiEvent
    data class UpdateTotalText(val value: String) : ReceiptScanUiEvent
    data object SaveSplitExpense : ReceiptScanUiEvent
    data object Cancel : ReceiptScanUiEvent
    data object Retry : ReceiptScanUiEvent
}

@Immutable
sealed interface ReceiptScanEffect {
    data class Saved(val message: String) : ReceiptScanEffect
    data object Dismissed : ReceiptScanEffect
    data class ShowError(val message: String) : ReceiptScanEffect
}
