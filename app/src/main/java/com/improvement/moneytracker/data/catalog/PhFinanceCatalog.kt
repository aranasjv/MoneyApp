package com.improvement.moneytracker.data.catalog

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.model.TransactionType

@Immutable
data class PhQuickTemplate(
    val id: String,
    val title: String,
    val amountMinor: Long,
    val categoryNameHint: String,
    val walletNameHint: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val iconKey: String
)

object PhFinanceCatalog {
    val quickTemplates: List<PhQuickTemplate> = listOf(
        PhQuickTemplate(
            id = "ph_coffee",
            title = "Coffee / Merienda",
            amountMinor = 14_500L, // ₱145
            categoryNameHint = "Coffee & Merienda",
            walletNameHint = "Maya",
            iconKey = "local_cafe"
        ),
        PhQuickTemplate(
            id = "ph_grab",
            title = "Grab / Commute",
            amountMinor = 22_000L, // ₱220
            categoryNameHint = "Transport & Commute",
            walletNameHint = "GCash",
            iconKey = "directions_car"
        ),
        PhQuickTemplate(
            id = "ph_load",
            title = "Mobile Load",
            amountMinor = 9_900L, // ₱99
            categoryNameHint = "Load & Internet",
            walletNameHint = "GCash",
            iconKey = "wifi"
        ),
        PhQuickTemplate(
            id = "ph_groceries",
            title = "Groceries",
            amountMinor = 85_000L, // ₱850
            categoryNameHint = "Groceries",
            walletNameHint = "Cash",
            iconKey = "shopping_cart"
        )
    )
}
