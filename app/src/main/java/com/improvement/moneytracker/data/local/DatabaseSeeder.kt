package com.improvement.moneytracker.data.local

import androidx.room.withTransaction
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.CalendarUtils
import java.time.LocalDate

object DatabaseSeeder {

    suspend fun seedIfEmpty(db: MoneyDatabase) {
        db.withTransaction {
            val walletDao = db.walletDao()
            val categoryDao = db.categoryDao()
            if (walletDao.countWallets() > 0 || categoryDao.countCategories() > 0) {
                return@withTransaction
            }

            val today = CalendarUtils.todayEpochDay()
            val nowMillis = System.currentTimeMillis()
            val cycleKey = CalendarUtils.currentCycleKey(cycleStartDay = 1, todayEpochDay = today)
            val todayDate = LocalDate.ofEpochDay(today)

            // 1. Starter PH Wallets with brand accents
            val cashId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Cash",
                    type = WalletType.CASH.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 250_000L, // ₱2,500
                    includeInSafeToSpend = true,
                    includeInNetWorth = true,
                    iconKey = "payments",
                    colorHex = "#64748B",
                    sortOrder = 0
                )
            )
            val gcashId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "GCash",
                    type = WalletType.E_WALLET.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 540_000L, // ₱5,400
                    includeInSafeToSpend = true,
                    includeInNetWorth = true,
                    iconKey = "account_balance_wallet",
                    colorHex = "#007DFE",
                    sortOrder = 1
                )
            )
            val mayaId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Maya",
                    type = WalletType.E_WALLET.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 320_000L, // ₱3,200
                    includeInSafeToSpend = true,
                    includeInNetWorth = true,
                    iconKey = "wallet",
                    colorHex = "#00B14F",
                    sortOrder = 2
                )
            )
            val bpiId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "BPI Payroll",
                    type = WalletType.BANK.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 1_850_000L, // ₱18,500
                    includeInSafeToSpend = true,
                    includeInNetWorth = true,
                    iconKey = "account_balance",
                    colorHex = "#B91C1C",
                    sortOrder = 3
                )
            )
            val seabankVaultId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "SeaBank Vault",
                    type = WalletType.SAVINGS_VAULT.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 3_500_000L, // ₱35,000
                    includeInSafeToSpend = false,
                    includeInNetWorth = true,
                    iconKey = "savings",
                    colorHex = "#0D9488",
                    sortOrder = 4
                )
            )
            val bpiCcId = walletDao.upsertWallet(
                WalletEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "BPI Rewards CC",
                    type = WalletType.CREDIT_CARD.name,
                    currencyCode = DEFAULT_CURRENCY_CODE,
                    initialBalanceMinor = 0L,
                    creditLimitMinor = 6_000_000L, // ₱60,000
                    statementDay = 12,
                    dueDay = 28,
                    includeInSafeToSpend = false,
                    includeInNetWorth = true,
                    iconKey = "credit_card",
                    colorHex = "#7C3AED",
                    sortOrder = 5
                )
            )

            // 2. Starter PH Expense & Income Categories
            val foodCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Food & Dining",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "restaurant",
                    colorHex = "#E11D48",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 0
                )
            )
            val groceriesCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Groceries",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "shopping_cart",
                    colorHex = "#15803D",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 1
                )
            )
            val transportCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Transport & Commute",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "directions_car",
                    colorHex = "#0891B2",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 2
                )
            )
            val billsCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Utilities & Bills",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "bolt",
                    colorHex = "#D97706",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 3
                )
            )
            val loadCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Load & Internet",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "wifi",
                    colorHex = "#2563EB",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 4
                )
            )
            val healthCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Health & Pharmacy",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "medical_services",
                    colorHex = "#0D9488",
                    budgetGroup = BudgetGroup.NEEDS.name,
                    isPreset = true,
                    sortOrder = 5
                )
            )
            val coffeeCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Coffee & Merienda",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "local_cafe",
                    colorHex = "#9333EA",
                    budgetGroup = BudgetGroup.WANTS.name,
                    isPreset = true,
                    sortOrder = 6
                )
            )
            val shoppingCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Shopping & Lifestyle",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "shopping_bag",
                    colorHex = "#DB2777",
                    budgetGroup = BudgetGroup.WANTS.name,
                    isPreset = true,
                    sortOrder = 7
                )
            )
            val savingsAllocCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Savings & Sinking Funds",
                    type = CategoryType.EXPENSE.name,
                    iconKey = "savings",
                    colorHex = "#006C51",
                    budgetGroup = BudgetGroup.SAVINGS.name,
                    isPreset = true,
                    sortOrder = 8
                )
            )

            val salaryCatId = categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Salary & Payroll",
                    type = CategoryType.INCOME.name,
                    iconKey = "work",
                    colorHex = "#15803D",
                    budgetGroup = BudgetGroup.SAVINGS.name,
                    isPreset = true,
                    sortOrder = 9
                )
            )
            categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Freelance & Sideline",
                    type = CategoryType.INCOME.name,
                    iconKey = "laptop_mac",
                    colorHex = "#0891B2",
                    budgetGroup = BudgetGroup.SAVINGS.name,
                    isPreset = true,
                    sortOrder = 10
                )
            )
            categoryDao.upsertCategory(
                CategoryEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Interest & Cashback",
                    type = CategoryType.INCOME.name,
                    iconKey = "trending_up",
                    colorHex = "#0D9488",
                    budgetGroup = BudgetGroup.SAVINGS.name,
                    isPreset = true,
                    sortOrder = 11
                )
            )

            // 3. Starter Tags
            val tagDao = db.tagDao()
            val reimbursableTagId = tagDao.upsertTag(
                TagEntity(ledgerId = DEFAULT_LEDGER_ID, name = "Reimbursable", colorHex = "#1D4ED8")
            )
            val workTagId = tagDao.upsertTag(
                TagEntity(ledgerId = DEFAULT_LEDGER_ID, name = "Work", colorHex = "#7C3AED")
            )
            tagDao.upsertTag(
                TagEntity(ledgerId = DEFAULT_LEDGER_ID, name = "Family", colorHex = "#0D9488")
            )

            // 4. Starter Budgets
            val budgetDao = db.budgetDao()
            budgetDao.upsertAll(
                listOf(
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = null, // Overall monthly budget
                        cycleKey = cycleKey,
                        limitMinor = 2_200_000L, // ₱22,000
                        rolloverEnabled = false,
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = foodCatId,
                        cycleKey = cycleKey,
                        limitMinor = 600_000L, // ₱6,000
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = groceriesCatId,
                        cycleKey = cycleKey,
                        limitMinor = 550_000L, // ₱5,500
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = transportCatId,
                        cycleKey = cycleKey,
                        limitMinor = 300_000L, // ₱3,000
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = billsCatId,
                        cycleKey = cycleKey,
                        limitMinor = 450_000L, // ₱4,500
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = coffeeCatId,
                        cycleKey = cycleKey,
                        limitMinor = 200_000L, // ₱2,000
                        alertThresholdPct = 80
                    ),
                    BudgetEntity(
                        ledgerId = DEFAULT_LEDGER_ID,
                        categoryId = savingsAllocCatId,
                        cycleKey = cycleKey,
                        limitMinor = 400_000L, // ₱4,000
                        alertThresholdPct = 80
                    )
                )
            )

            // 5. Starter PH Bills
            val billDao = db.billDao()
            val dueSoonDay = todayDate.plusDays(2).dayOfMonth.coerceIn(1, 28)
            val laterDueDay = todayDate.plusDays(7).dayOfMonth.coerceIn(1, 28)
            val paidDay = todayDate.minusDays(2).dayOfMonth.coerceIn(1, 28)

            billDao.upsertBill(
                BillEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Meralco Electricity",
                    amountMinor = 245_000L, // ₱2,450
                    isVariableAmount = true,
                    dueDayOfMonth = dueSoonDay,
                    frequency = BillFrequency.MONTHLY.name,
                    walletId = gcashId,
                    categoryId = billsCatId,
                    remindDaysBefore = 3,
                    lastPaidCycleKey = null,
                    isActive = true
                )
            )
            billDao.upsertBill(
                BillEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Converge Fiber",
                    amountMinor = 150_000L, // ₱1,500
                    isVariableAmount = false,
                    dueDayOfMonth = paidDay,
                    frequency = BillFrequency.MONTHLY.name,
                    walletId = bpiId,
                    categoryId = loadCatId,
                    remindDaysBefore = 3,
                    lastPaidCycleKey = cycleKey,
                    isActive = true
                )
            )
            billDao.upsertBill(
                BillEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Maynilad Water",
                    amountMinor = 42_000L, // ₱420
                    isVariableAmount = true,
                    dueDayOfMonth = laterDueDay,
                    frequency = BillFrequency.MONTHLY.name,
                    walletId = gcashId,
                    categoryId = billsCatId,
                    remindDaysBefore = 3,
                    lastPaidCycleKey = null,
                    isActive = true
                )
            )

            // 6. Starter Savings Goals
            val goalDao = db.savingsGoalDao()
            val efGoalId = goalDao.upsertGoal(
                SavingsGoalEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Emergency Fund",
                    targetAmountMinor = 10_000_000L, // ₱100,000
                    savedAmountMinor = 3_500_000L, // ₱35,000
                    targetEpochDay = today + 240L,
                    linkedWalletId = seabankVaultId,
                    iconKey = "shield",
                    colorHex = "#0D9488",
                    isCompleted = false
                )
            )
            goalDao.insertContribution(
                GoalContributionEntity(
                    goalId = efGoalId,
                    amountMinor = 500_000L,
                    epochDay = today - 5L,
                    note = "Payday allocation"
                )
            )

            val travelGoalId = goalDao.upsertGoal(
                SavingsGoalEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    name = "Japan Trip Fund",
                    targetAmountMinor = 6_000_000L, // ₱60,000
                    savedAmountMinor = 1_200_000L, // ₱12,000
                    targetEpochDay = today + 300L,
                    linkedWalletId = seabankVaultId,
                    iconKey = "flight",
                    colorHex = "#0891B2",
                    isCompleted = false
                )
            )
            goalDao.insertContribution(
                GoalContributionEntity(
                    goalId = travelGoalId,
                    amountMinor = 300_000L,
                    epochDay = today - 3L,
                    note = "Monthly sinking fund"
                )
            )

            // 7. Realistic Sample Transactions (current cycle)
            val txDao = db.transactionDao()
            val cycleStartEpoch = CalendarUtils.cycleDateRange(cycleKey, cycleStartDay = 1).first
            fun dayInCycle(offsetFromToday: Long): Long =
                (today - offsetFromToday).coerceAtLeast(cycleStartEpoch)

            // Income: Salary
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.INCOME.name,
                    amountMinor = 2_800_000L, // ₱28,000
                    walletId = bpiId,
                    categoryId = salaryCatId,
                    epochDay = cycleStartEpoch,
                    timestampMillis = nowMillis - 5 * 86_400_000L,
                    merchant = "Payroll Deposit",
                    notes = "Net payday",
                    analysisSource = AnalysisSource.MANUAL.name
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )

            // Transfer: BPI -> GCash
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.TRANSFER.name,
                    amountMinor = 300_000L, // ₱3,000
                    walletId = bpiId,
                    toWalletId = gcashId,
                    epochDay = dayInCycle(3),
                    timestampMillis = nowMillis - 3 * 86_400_000L,
                    merchant = "GCash Cash-In",
                    notes = "Weekly e-wallet top-up",
                    analysisSource = AnalysisSource.MANUAL.name
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )

            // Expense: Paid Converge Fiber bill
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = 150_000L, // ₱1,500
                    walletId = bpiId,
                    categoryId = loadCatId,
                    epochDay = dayInCycle(2),
                    timestampMillis = nowMillis - 2 * 86_400_000L,
                    merchant = "Converge Fiber",
                    notes = "Monthly internet bill",
                    analysisSource = AnalysisSource.MANUAL.name
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )

            // Expense with Splits: Supermarket run on BPI CC
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = 225_000L, // ₱2,250
                    walletId = bpiCcId,
                    categoryId = groceriesCatId,
                    epochDay = dayInCycle(2),
                    timestampMillis = nowMillis - 2 * 86_400_000L + 3_600_000L,
                    merchant = "SM Supermarket",
                    notes = "Weekly pantry + toiletries",
                    analysisSource = AnalysisSource.MANUAL.name
                ),
                splits = listOf(
                    TransactionSplitEntity(
                        transactionId = 0L,
                        categoryId = groceriesCatId,
                        amountMinor = 180_000L,
                        memo = "Food & pantry"
                    ),
                    TransactionSplitEntity(
                        transactionId = 0L,
                        categoryId = shoppingCatId,
                        amountMinor = 45_000L,
                        memo = "Household items"
                    )
                ),
                tagIds = emptyList()
            )

            // Expense: Grab Car (Work reimbursable)
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = 24_500L, // ₱245
                    walletId = gcashId,
                    categoryId = transportCatId,
                    epochDay = dayInCycle(1),
                    timestampMillis = nowMillis - 86_400_000L,
                    merchant = "GrabCar",
                    notes = "Client meeting commute",
                    analysisSource = AnalysisSource.MANUAL.name,
                    isFavorite = true
                ),
                splits = emptyList(),
                tagIds = listOf(reimbursableTagId, workTagId)
            )

            // Today's Expenses: Coffee + Lunch
            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = 14_500L, // ₱145
                    walletId = mayaId,
                    categoryId = coffeeCatId,
                    epochDay = today,
                    timestampMillis = nowMillis - 10_800_000L,
                    merchant = "Pickup Coffee",
                    notes = "Iced Spanish Latte",
                    analysisSource = AnalysisSource.MANUAL.name,
                    isFavorite = true
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )

            txDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = DEFAULT_LEDGER_ID,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = 22_000L, // ₱220
                    walletId = cashId,
                    categoryId = foodCatId,
                    epochDay = today,
                    timestampMillis = nowMillis - 3_600_000L,
                    merchant = "Jollibee",
                    notes = "Chickenjoy lunch",
                    analysisSource = AnalysisSource.MANUAL.name
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )
        }
    }
}
