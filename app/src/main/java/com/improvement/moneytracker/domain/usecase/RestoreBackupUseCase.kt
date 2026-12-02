package com.improvement.moneytracker.domain.usecase

import androidx.room.withTransaction
import com.improvement.moneytracker.core.datastore.BackupFileGateway
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.BackupPayload
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestoreBackupUseCase @Inject constructor(
    private val db: MoneyDatabase,
    private val settingsDataStore: MoneySettingsDataStore,
    private val fileGateway: BackupFileGateway,
    private val json: Json
) {
    suspend fun restoreFromJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<BackupPayload>(rawJson)

            db.withTransaction {
                val snapshotDao = db.netWorthSnapshotDao()
                val recurringDao = db.recurringRuleDao()
                val goalDao = db.savingsGoalDao()
                val billDao = db.billDao()
                val budgetDao = db.budgetDao()
                val txDao = db.transactionDao()
                val tagDao = db.tagDao()
                val categoryDao = db.categoryDao()
                val walletDao = db.walletDao()

                // Clear in reverse FK dependency order
                snapshotDao.clearAllSnapshots()
                recurringDao.clearAllRules()
                goalDao.clearAllContributions()
                goalDao.clearAllGoals()
                billDao.clearAllBills()
                budgetDao.clearAllBudgets()
                txDao.clearAllTransactions()
                tagDao.clearAllTags()
                categoryDao.clearAllCategories()
                walletDao.clearAllWallets()

                val walletIdMap = HashMap<Long, Long>()
                payload.wallets.forEach { wallet ->
                    val newId = walletDao.upsertWallet(wallet.toEntity().copy(id = 0L))
                    walletIdMap[wallet.id] = newId
                }

                val categoryIdMap = HashMap<Long, Long>()
                payload.categories.forEach { category ->
                    val newId = categoryDao.upsertCategory(category.toEntity().copy(id = 0L))
                    categoryIdMap[category.id] = newId
                }

                val tagIdMap = HashMap<Long, Long>()
                payload.tags.forEach { tag ->
                    val newId = tagDao.upsertTag(tag.toEntity().copy(id = 0L))
                    tagIdMap[tag.id] = newId
                }

                val goalIdMap = HashMap<Long, Long>()
                payload.savingsGoals.forEach { goal ->
                    val mappedLinkedWallet = goal.linkedWalletId?.let { walletIdMap[it] }
                    val newId = goalDao.upsertGoal(
                        goal.toEntity().copy(id = 0L, linkedWalletId = mappedLinkedWallet)
                    )
                    goalIdMap[goal.id] = newId
                }

                val billIdMap = HashMap<Long, Long>()
                payload.bills.forEach { bill ->
                    val mappedWallet = walletIdMap[bill.walletId] ?: return@forEach
                    val mappedCat = categoryIdMap[bill.categoryId] ?: return@forEach
                    val newId = billDao.upsertBill(
                        bill.toEntity().copy(
                            id = 0L,
                            walletId = mappedWallet,
                            categoryId = mappedCat
                        )
                    )
                    billIdMap[bill.id] = newId
                }

                val recurringRuleIdMap = HashMap<Long, Long>()
                payload.recurringRules.forEach { rule ->
                    val mappedWallet = walletIdMap[rule.walletId] ?: return@forEach
                    val mappedToWallet = rule.toWalletId?.let { walletIdMap[it] }
                    val mappedCategory = rule.categoryId?.let { categoryIdMap[it] }
                    val newId = recurringDao.upsertRule(
                        rule.toEntity().copy(
                            id = 0L,
                            walletId = mappedWallet,
                            toWalletId = mappedToWallet,
                            categoryId = mappedCategory
                        )
                    )
                    recurringRuleIdMap[rule.id] = newId
                }

                val txIdMap = HashMap<Long, Long>()
                payload.transactions.forEach { tx ->
                    val mappedWallet = walletIdMap[tx.walletId] ?: return@forEach
                    val mappedToWallet = tx.toWalletId?.let { walletIdMap[it] }
                    val mappedCategory = tx.categoryId?.let { categoryIdMap[it] }
                    val mappedBill = tx.billId?.let { billIdMap[it] }
                    val mappedGoal = tx.goalId?.let { goalIdMap[it] }
                    val mappedRule = tx.recurringRuleId?.let { recurringRuleIdMap[it] }
                    val mappedSplits = tx.splits.mapNotNull { split ->
                        val splitCat = categoryIdMap[split.categoryId] ?: return@mapNotNull null
                        split.toEntity(transactionIdOverride = 0L).copy(id = 0L, categoryId = splitCat)
                    }
                    val mappedTagIds = tx.tags.mapNotNull { tagIdMap[it.id] }
                    val newTxId = txDao.upsertTransactionWithDetails(
                        entity = tx.toEntity().copy(
                            id = 0L,
                            walletId = mappedWallet,
                            toWalletId = mappedToWallet,
                            categoryId = mappedCategory,
                            billId = mappedBill,
                            goalId = mappedGoal,
                            recurringRuleId = mappedRule,
                            receiptPhotoPath = null
                        ),
                        splits = mappedSplits,
                        tagIds = mappedTagIds
                    )
                    txIdMap[tx.id] = newTxId
                }

                payload.budgets.forEach { budget ->
                    val mappedCategory = budget.categoryId?.let { categoryIdMap[it] }
                    budgetDao.upsertBudget(
                        budget.toEntity().copy(id = 0L, categoryId = mappedCategory)
                    )
                }

                payload.goalContributions.forEach { contribution ->
                    val mappedGoal = goalIdMap[contribution.goalId] ?: return@forEach
                    val mappedTx = contribution.transactionId?.let { txIdMap[it] }
                    goalDao.insertContribution(
                        contribution.toEntity(goalIdOverride = mappedGoal).copy(
                            id = 0L,
                            transactionId = mappedTx
                        )
                    )
                }

                if (payload.netWorthSnapshots.isNotEmpty()) {
                    snapshotDao.upsertAll(payload.netWorthSnapshots.map { it.toEntity() })
                }
            }

            // Restore settings in DataStore (excluding encrypted API keys & PIN)
            val s = payload.settings
            runCatching { ThemeMode.valueOf(s.themeMode) }.getOrNull()?.let {
                settingsDataStore.setThemeMode(it)
            }
            settingsDataStore.setCurrencyCode(s.currencyCode)
            settingsDataStore.setBudgetCycleStartDay(s.budgetCycleStartDay)
            runCatching { PayCycleMode.valueOf(s.payCycleMode) }.getOrNull()?.let {
                settingsDataStore.setPayCycleMode(it)
            }
            settingsDataStore.setHideAmountsPrivacyMode(s.hideAmountsPrivacyMode)
            settingsDataStore.setActiveLedgerId(s.activeLedgerId)
            settingsDataStore.setBillRemindersEnabled(s.billRemindersEnabled)
            settingsDataStore.setOverspendAlertsEnabled(s.overspendAlertsEnabled)
            settingsDataStore.setDailyLogNudgeEnabled(s.dailyLogNudgeEnabled)
            settingsDataStore.setBiometricLockEnabled(s.biometricLockEnabled)
            runCatching { AiProvider.valueOf(s.aiProvider) }.getOrNull()?.let {
                settingsDataStore.setAiProvider(it)
            }
            settingsDataStore.setGeminiModel(s.geminiModel)
            settingsDataStore.setDeepseekModel(s.deepseekModel)

            "Restored ${payload.wallets.size} wallets, ${payload.transactions.size} transactions, and ${payload.budgets.size} budgets"
        }
    }

    suspend operator fun invoke(sourceUriString: String): Result<String> {
        val raw = fileGateway.readUtf8(sourceUriString).getOrElse { return Result.failure(it) }
        return restoreFromJson(raw)
    }
}
