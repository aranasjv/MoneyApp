package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType

object BudgetAutoAllocator {

    private const val NEEDS_PCT = 50
    private const val WANTS_PCT = 30
    private const val SAVINGS_PCT = 20

    fun allocate(
        monthlyNetIncomeMinor: Long,
        categories: List<CategoryModel>
    ): List<AutoBudgetAllocationItem> {
        if (monthlyNetIncomeMinor <= 0L) return emptyList()

        val expenseCategories = categories.filter {
            it.type == CategoryType.EXPENSE && !it.isArchived
        }
        if (expenseCategories.isEmpty()) return emptyList()

        val needsCats = expenseCategories.filter { it.budgetGroup == BudgetGroup.NEEDS }
        val wantsCats = expenseCategories.filter { it.budgetGroup == BudgetGroup.WANTS }
        val savingsCats = expenseCategories.filter { it.budgetGroup == BudgetGroup.SAVINGS }

        val rawBuckets = mapOf(
            BudgetGroup.NEEDS to ((monthlyNetIncomeMinor * NEEDS_PCT) / 100L),
            BudgetGroup.WANTS to ((monthlyNetIncomeMinor * WANTS_PCT) / 100L),
            BudgetGroup.SAVINGS to ((monthlyNetIncomeMinor * SAVINGS_PCT) / 100L)
        )

        val allocations = mutableListOf<AutoBudgetAllocationItem>()
        allocations += distributeGroup(BudgetGroup.NEEDS, NEEDS_PCT, rawBuckets.getValue(BudgetGroup.NEEDS), needsCats)
        allocations += distributeGroup(BudgetGroup.WANTS, WANTS_PCT, rawBuckets.getValue(BudgetGroup.WANTS), wantsCats)
        allocations += distributeGroup(BudgetGroup.SAVINGS, SAVINGS_PCT, rawBuckets.getValue(BudgetGroup.SAVINGS), savingsCats)
        return allocations
    }

    private fun distributeGroup(
        group: BudgetGroup,
        groupPct: Int,
        totalGroupMinor: Long,
        categories: List<CategoryModel>
    ): List<AutoBudgetAllocationItem> {
        if (categories.isEmpty() || totalGroupMinor <= 0L) return emptyList()
        val count = categories.size.toLong()
        val base = totalGroupMinor / count
        var remainder = totalGroupMinor % count

        return categories.map { cat ->
            val extra = if (remainder > 0L) {
                remainder--
                1L
            } else {
                0L
            }
            AutoBudgetAllocationItem(
                categoryId = cat.id,
                categoryName = cat.name,
                budgetGroup = group,
                suggestedLimitMinor = base + extra,
                groupSharePct = groupPct
            )
        }
    }
}
