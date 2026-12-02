package com.improvement.moneytracker.feature.quickadd.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.catalog.PhFinanceCatalog
import com.improvement.moneytracker.data.catalog.PhQuickTemplate
import com.improvement.moneytracker.domain.WalletWithBalance

/**
 * Pre-population payload for [QuickAddTransactionSheet] supporting Pay Card, Pay Bill,
 * Edit Transaction, and contextual quick entry across Home, Ledger, and Plan tabs.
 */
@Immutable
data class QuickAddPrefill(
    val transactionId: Long? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long? = null,
    val walletId: Long? = null,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val merchant: String = "",
    val note: String = "",
    val billId: Long? = null,
    val epochDay: Long? = null
)

fun TransactionModel.toQuickAddPrefill(): QuickAddPrefill = QuickAddPrefill(
    transactionId = id,
    type = type,
    amountMinor = amountMinor,
    walletId = walletId,
    toWalletId = toWalletId,
    categoryId = categoryId,
    merchant = merchant,
    note = notes,
    billId = billId,
    epochDay = epochDay
)

@Immutable
sealed interface QuickAddUiState {
    data object Loading : QuickAddUiState

    @Immutable
    data class Success(
        val isEditing: Boolean = false,
        val editingTransactionId: Long? = null,
        val billId: Long? = null,
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val type: TransactionType = TransactionType.EXPENSE,
        val expression: String = "",
        val evaluatedAmountMinor: Long = 0L,
        val hasActiveOperator: Boolean = false,
        val activeOperator: Char? = null,
        val wallets: List<WalletWithBalance> = emptyList(),
        val selectedWalletId: Long? = null,
        val selectedToWalletId: Long? = null,
        val categories: List<CategoryModel> = emptyList(),
        val selectedCategoryId: Long? = null,
        val isSplit7030Enabled: Boolean = false,
        val secondaryCategoryId: Long? = null,
        val tags: List<TagModel> = emptyList(),
        val selectedTagIds: Set<Long> = emptySet(),
        val merchant: String = "",
        val note: String = "",
        val epochDay: Long = 0L,
        val quickTemplates: List<PhQuickTemplate> = PhFinanceCatalog.quickTemplates,
        val isSaving: Boolean = false,
        val validationError: String? = null,
        val existingReceiptPhotoPath: String? = null,
        val existingIsFavorite: Boolean = false,
        val existingAnalysisSource: AnalysisSource = AnalysisSource.MANUAL
    ) : QuickAddUiState

    @Immutable
    data class Error(val message: String) : QuickAddUiState
}

@Immutable
sealed interface QuickAddUiEvent {
    data class SelectType(val type: TransactionType) : QuickAddUiEvent
    data class KeypadKey(val key: String) : QuickAddUiEvent
    data class QuickIncrement(val deltaMinor: Long) : QuickAddUiEvent
    data class ApplyQuickTemplate(val template: PhQuickTemplate) : QuickAddUiEvent
    data class SelectWallet(val walletId: Long) : QuickAddUiEvent
    data class SelectToWallet(val walletId: Long) : QuickAddUiEvent
    data class SelectCategory(val categoryId: Long) : QuickAddUiEvent
    data class ToggleSplit7030(val enabled: Boolean) : QuickAddUiEvent
    data class SelectSecondaryCategory(val categoryId: Long) : QuickAddUiEvent
    data class ToggleTag(val tagId: Long) : QuickAddUiEvent
    data class UpdateMerchant(val value: String) : QuickAddUiEvent
    data class UpdateNote(val value: String) : QuickAddUiEvent
    data class SelectDate(val epochDay: Long) : QuickAddUiEvent
    data object Save : QuickAddUiEvent
    data object Retry : QuickAddUiEvent
}

@Immutable
sealed interface QuickAddEffect {
    data class Saved(val message: String) : QuickAddEffect
    data class Error(val message: String) : QuickAddEffect
}
