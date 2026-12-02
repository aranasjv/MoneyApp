package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetAutoAllocatorTest {

    @Test
    fun `allocate splits income 50-30-20 across active expense categories without rounding loss`() {
        val categories = listOf(
            CategoryModel(id = 1L, name = "Food", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.NEEDS),
            CategoryModel(id = 2L, name = "Bills", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.NEEDS),
            CategoryModel(id = 3L, name = "Transport", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.NEEDS),
            CategoryModel(id = 4L, name = "Coffee", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.WANTS),
            CategoryModel(id = 5L, name = "Shopping", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.WANTS),
            CategoryModel(id = 6L, name = "Sinking Fund", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.SAVINGS),
            CategoryModel(id = 7L, name = "Salary", type = CategoryType.INCOME, budgetGroup = BudgetGroup.SAVINGS),
            CategoryModel(id = 8L, name = "Archived", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.WANTS, isArchived = true)
        )

        val netIncomeMinor = 3_000_000L // ₱30,000
        val allocations = BudgetAutoAllocator.allocate(netIncomeMinor, categories)

        // Income and archived categories must be excluded
        assertEquals(6, allocations.size)
        assertTrue(allocations.none { it.categoryId == 7L || it.categoryId == 8L })

        val needsTotal = allocations.filter { it.budgetGroup == BudgetGroup.NEEDS }.sumOf { it.suggestedLimitMinor }
        val wantsTotal = allocations.filter { it.budgetGroup == BudgetGroup.WANTS }.sumOf { it.suggestedLimitMinor }
        val savingsTotal = allocations.filter { it.budgetGroup == BudgetGroup.SAVINGS }.sumOf { it.suggestedLimitMinor }

        assertEquals(1_500_000L, needsTotal) // 50%
        assertEquals(900_000L, wantsTotal)   // 30%
        assertEquals(600_000L, savingsTotal) // 20%
        assertEquals(netIncomeMinor, allocations.sumOf { it.suggestedLimitMinor })
    }

    @Test
    fun `allocate returns empty list for zero or negative income`() {
        val categories = listOf(
            CategoryModel(id = 1L, name = "Food", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.NEEDS)
        )
        assertTrue(BudgetAutoAllocator.allocate(0L, categories).isEmpty())
        assertTrue(BudgetAutoAllocator.allocate(-50_000L, categories).isEmpty())
    }
}
