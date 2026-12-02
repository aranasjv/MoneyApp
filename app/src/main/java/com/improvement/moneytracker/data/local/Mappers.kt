package com.improvement.moneytracker.data.local

import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.GoalContributionModel
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionSplitModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType

fun WalletEntity.toModel(): WalletModel = WalletModel(
    id = id,
    ledgerId = ledgerId,
    name = name,
    type = runCatching { WalletType.valueOf(type) }.getOrDefault(WalletType.CASH),
    currencyCode = currencyCode,
    initialBalanceMinor = initialBalanceMinor,
    creditLimitMinor = creditLimitMinor,
    statementDay = statementDay,
    dueDay = dueDay,
    includeInSafeToSpend = includeInSafeToSpend,
    includeInNetWorth = includeInNetWorth,
    iconKey = iconKey,
    colorHex = colorHex,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun WalletModel.toEntity(): WalletEntity = WalletEntity(
    id = id,
    ledgerId = ledgerId,
    name = name,
    type = type.name,
    currencyCode = currencyCode,
    initialBalanceMinor = initialBalanceMinor,
    creditLimitMinor = creditLimitMinor,
    statementDay = statementDay,
    dueDay = dueDay,
    includeInSafeToSpend = includeInSafeToSpend,
    includeInNetWorth = includeInNetWorth,
    iconKey = iconKey,
    colorHex = colorHex,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun CategoryEntity.toModel(): CategoryModel = CategoryModel(
    id = id,
    ledgerId = ledgerId,
    name = name,
    type = runCatching { CategoryType.valueOf(type) }.getOrDefault(CategoryType.EXPENSE),
    iconKey = iconKey,
    colorHex = colorHex,
    budgetGroup = runCatching { BudgetGroup.valueOf(budgetGroup) }.getOrDefault(BudgetGroup.NEEDS),
    isPreset = isPreset,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun CategoryModel.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    ledgerId = ledgerId,
    name = name,
    type = type.name,
    iconKey = iconKey,
    colorHex = colorHex,
    budgetGroup = budgetGroup.name,
    isPreset = isPreset,
    isArchived = isArchived,
    sortOrder = sortOrder
)

fun TransactionSplitEntity.toModel(): TransactionSplitModel = TransactionSplitModel(
    id = id,
    transactionId = transactionId,
    categoryId = categoryId,
    amountMinor = amountMinor,
    memo = memo
)

fun TransactionSplitModel.toEntity(transactionIdOverride: Long = transactionId): TransactionSplitEntity =
    TransactionSplitEntity(
        id = id,
        transactionId = transactionIdOverride,
        categoryId = categoryId,
        amountMinor = amountMinor,
        memo = memo
    )

fun TagEntity.toModel(): TagModel = TagModel(
    id = id,
    ledgerId = ledgerId,
    name = name,
    colorHex = colorHex
)

fun TagModel.toEntity(): TagEntity = TagEntity(
    id = id,
    ledgerId = ledgerId,
    name = name,
    colorHex = colorHex
)

fun TransactionWithDetailsRelation.toModel(): TransactionModel = TransactionModel(
    id = transaction.id,
    ledgerId = transaction.ledgerId,
    type = runCatching { TransactionType.valueOf(transaction.type) }.getOrDefault(TransactionType.EXPENSE),
    amountMinor = transaction.amountMinor,
    walletId = transaction.walletId,
    toWalletId = transaction.toWalletId,
    categoryId = transaction.categoryId,
    linkedTransactionId = transaction.linkedTransactionId,
    epochDay = transaction.epochDay,
    timestampMillis = transaction.timestampMillis,
    merchant = transaction.merchant,
    notes = transaction.notes,
    receiptPhotoPath = transaction.receiptPhotoPath,
    analysisSource = runCatching { AnalysisSource.valueOf(transaction.analysisSource) }.getOrDefault(AnalysisSource.MANUAL),
    billId = transaction.billId,
    goalId = transaction.goalId,
    isPending = transaction.isPending,
    isFavorite = transaction.isFavorite,
    splits = splits.map { it.toModel() },
    tags = tags.map { it.toModel() }
)

fun TransactionModel.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    ledgerId = ledgerId,
    type = type.name,
    amountMinor = amountMinor,
    walletId = walletId,
    toWalletId = toWalletId,
    categoryId = categoryId,
    linkedTransactionId = linkedTransactionId,
    epochDay = epochDay,
    timestampMillis = timestampMillis,
    merchant = merchant,
    notes = notes,
    receiptPhotoPath = receiptPhotoPath,
    analysisSource = analysisSource.name,
    billId = billId,
    goalId = goalId,
    isPending = isPending,
    isFavorite = isFavorite
)

fun BudgetEntity.toModel(): BudgetModel = BudgetModel(
    id = id,
    ledgerId = ledgerId,
    categoryId = categoryId,
    cycleKey = cycleKey,
    limitMinor = limitMinor,
    rolloverEnabled = rolloverEnabled,
    alertThresholdPct = alertThresholdPct
)

fun BudgetModel.toEntity(): BudgetEntity = BudgetEntity(
    id = id,
    ledgerId = ledgerId,
    categoryId = categoryId,
    cycleKey = cycleKey,
    limitMinor = limitMinor,
    rolloverEnabled = rolloverEnabled,
    alertThresholdPct = alertThresholdPct
)

fun BillEntity.toModel(): BillModel = BillModel(
    id = id,
    ledgerId = ledgerId,
    name = name,
    amountMinor = amountMinor,
    isVariableAmount = isVariableAmount,
    dueDayOfMonth = dueDayOfMonth,
    frequency = runCatching { BillFrequency.valueOf(frequency) }.getOrDefault(BillFrequency.MONTHLY),
    walletId = walletId,
    categoryId = categoryId,
    remindDaysBefore = remindDaysBefore,
    autoPost = autoPost,
    lastPaidCycleKey = lastPaidCycleKey,
    isActive = isActive
)

fun BillModel.toEntity(): BillEntity = BillEntity(
    id = id,
    ledgerId = ledgerId,
    name = name,
    amountMinor = amountMinor,
    isVariableAmount = isVariableAmount,
    dueDayOfMonth = dueDayOfMonth,
    frequency = frequency.name,
    walletId = walletId,
    categoryId = categoryId,
    remindDaysBefore = remindDaysBefore,
    autoPost = autoPost,
    lastPaidCycleKey = lastPaidCycleKey,
    isActive = isActive
)

fun SavingsGoalEntity.toModel(): SavingsGoalModel = SavingsGoalModel(
    id = id,
    ledgerId = ledgerId,
    name = name,
    targetAmountMinor = targetAmountMinor,
    savedAmountMinor = savedAmountMinor,
    targetEpochDay = targetEpochDay,
    linkedWalletId = linkedWalletId,
    iconKey = iconKey,
    colorHex = colorHex,
    isCompleted = isCompleted
)

fun SavingsGoalModel.toEntity(): SavingsGoalEntity = SavingsGoalEntity(
    id = id,
    ledgerId = ledgerId,
    name = name,
    targetAmountMinor = targetAmountMinor,
    savedAmountMinor = savedAmountMinor,
    targetEpochDay = targetEpochDay,
    linkedWalletId = linkedWalletId,
    iconKey = iconKey,
    colorHex = colorHex,
    isCompleted = isCompleted
)

fun GoalContributionEntity.toModel(): GoalContributionModel = GoalContributionModel(
    id = id,
    goalId = goalId,
    transactionId = transactionId,
    amountMinor = amountMinor,
    epochDay = epochDay,
    note = note
)

fun GoalContributionModel.toEntity(goalIdOverride: Long = goalId): GoalContributionEntity =
    GoalContributionEntity(
        id = id,
        goalId = goalIdOverride,
        transactionId = transactionId,
        amountMinor = amountMinor,
        epochDay = epochDay,
        note = note
    )
