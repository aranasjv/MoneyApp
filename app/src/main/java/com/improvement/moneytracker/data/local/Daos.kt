package com.improvement.moneytracker.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class TransactionWithDetailsRelation(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId"
    )
    val splits: List<TransactionSplitEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = TransactionTagCrossRef::class,
            parentColumn = "transactionId",
            entityColumn = "tagId"
        )
    )
    val tags: List<TagEntity>
)

data class GoalWithContributionsRelation(
    @Embedded val goal: SavingsGoalEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "goalId"
    )
    val contributions: List<GoalContributionEntity>
)

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE ledgerId = :ledgerId AND isArchived = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveWallets(ledgerId: String): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE ledgerId = :ledgerId ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    fun observeAllWallets(ledgerId: String): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY ledgerId ASC, sortOrder ASC, id ASC")
    suspend fun getAllWalletsOnce(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getWalletById(id: Long): WalletEntity?

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun countWallets(): Int

    @Query("SELECT COUNT(*) FROM wallets WHERE ledgerId = :ledgerId")
    suspend fun countWalletsForLedger(ledgerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallets: List<WalletEntity>)

    @Query("UPDATE wallets SET isArchived = :archived WHERE id = :walletId")
    suspend fun setArchived(walletId: Long, archived: Boolean)

    @Query("DELETE FROM wallets WHERE id = :walletId")
    suspend fun deleteWallet(walletId: Long)

    @Query("DELETE FROM wallets")
    suspend fun clearAllWallets()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE ledgerId = :ledgerId AND isArchived = 0 ORDER BY type ASC, sortOrder ASC, id ASC")
    fun observeActiveCategories(ledgerId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE ledgerId = :ledgerId ORDER BY isArchived ASC, type ASC, sortOrder ASC, id ASC")
    fun observeAllCategories(ledgerId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY ledgerId ASC, sortOrder ASC, id ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Query("SELECT COUNT(*) FROM categories WHERE ledgerId = :ledgerId")
    suspend fun countCategoriesForLedger(ledgerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET isArchived = :archived WHERE id = :categoryId")
    suspend fun setArchived(categoryId: Long, archived: Boolean)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategory(categoryId: Long)

    @Query("DELETE FROM categories")
    suspend fun clearAllCategories()
}

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions WHERE ledgerId = :ledgerId AND isPending = 0 ORDER BY epochDay DESC, timestampMillis DESC, id DESC")
    fun observeTransactionsByLedger(ledgerId: String): Flow<List<TransactionWithDetailsRelation>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE ledgerId = :ledgerId AND isPending = 1 ORDER BY epochDay ASC, id ASC")
    fun observePendingTransactionsByLedger(ledgerId: String): Flow<List<TransactionWithDetailsRelation>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE ledgerId = :ledgerId AND isFavorite = 1 ORDER BY timestampMillis DESC, id DESC")
    fun observeFavoriteTransactions(ledgerId: String): Flow<List<TransactionWithDetailsRelation>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY epochDay DESC, timestampMillis DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionWithDetailsRelation>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): TransactionWithDetailsRelation?

    @Query("SELECT COUNT(*) FROM transactions WHERE receiptPhotoPath = :photoPath")
    suspend fun countByReceiptPhotoPath(photoPath: String): Int

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countTransactions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<TransactionSplitEntity>)

    @Query("DELETE FROM transaction_splits WHERE transactionId = :transactionId")
    suspend fun deleteSplitsForTransaction(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTagCrossRefs(refs: List<TransactionTagCrossRef>)

    @Query("DELETE FROM transaction_tags WHERE transactionId = :transactionId")
    suspend fun deleteTagRefsForTransaction(transactionId: Long)

    @Transaction
    suspend fun upsertTransactionWithDetails(
        entity: TransactionEntity,
        splits: List<TransactionSplitEntity>,
        tagIds: List<Long>
    ): Long {
        val txId = upsertTransaction(entity)
        deleteSplitsForTransaction(txId)
        if (splits.isNotEmpty()) {
            insertSplits(splits.map { it.copy(id = 0L, transactionId = txId) })
        }
        deleteTagRefsForTransaction(txId)
        if (tagIds.isNotEmpty()) {
            insertTagCrossRefs(tagIds.distinct().map { tagId ->
                TransactionTagCrossRef(transactionId = txId, tagId = tagId)
            })
        }
        return txId
    }

    @Query("UPDATE transactions SET isPending = 0 WHERE id = :transactionId")
    suspend fun approvePendingTransaction(transactionId: Long)

    @Query("UPDATE transactions SET isFavorite = :isFavorite WHERE id = :transactionId")
    suspend fun setFavorite(transactionId: Long, isFavorite: Boolean)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransaction(transactionId: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags WHERE ledgerId = :ledgerId ORDER BY name ASC")
    fun observeTagsByLedger(ledgerId: String): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY ledgerId ASC, name ASC")
    suspend fun getAllTagsOnce(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE ledgerId = :ledgerId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findTagByName(ledgerId: String, name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TagEntity): Long

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTag(tagId: Long)

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId ORDER BY cycleKey DESC, categoryId ASC")
    fun observeBudgetsByLedger(ledgerId: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId AND cycleKey = :cycleKey ORDER BY categoryId ASC")
    fun observeBudgetsForCycle(ledgerId: String, cycleKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId AND cycleKey = :cycleKey")
    suspend fun getBudgetsForCycleOnce(ledgerId: String, cycleKey: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets ORDER BY ledgerId ASC, cycleKey DESC, id ASC")
    suspend fun getAllBudgetsOnce(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE ledgerId = :ledgerId AND cycleKey = :cycleKey AND ((:categoryId IS NULL AND categoryId IS NULL) OR categoryId = :categoryId) LIMIT 1")
    suspend fun findBudget(ledgerId: String, cycleKey: String, categoryId: Long?): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    suspend fun deleteBudget(budgetId: Long)

    @Query("DELETE FROM budgets WHERE ledgerId = :ledgerId AND cycleKey = :cycleKey AND categoryId IS NOT NULL")
    suspend fun clearCategoryBudgetsForCycle(ledgerId: String, cycleKey: String)

    @Query("DELETE FROM budgets")
    suspend fun clearAllBudgets()
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE ledgerId = :ledgerId ORDER BY isActive DESC, dueDayOfMonth ASC, id ASC")
    fun observeBillsByLedger(ledgerId: String): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE isActive = 1")
    suspend fun getAllActiveBillsOnce(): List<BillEntity>

    @Query("SELECT * FROM bills ORDER BY ledgerId ASC, dueDayOfMonth ASC, id ASC")
    suspend fun getAllBillsOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :billId")
    suspend fun getBillById(billId: Long): BillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBill(bill: BillEntity): Long

    @Query("UPDATE bills SET lastPaidCycleKey = :cycleKey WHERE id = :billId")
    suspend fun markPaidForCycle(billId: Long, cycleKey: String)

    @Query("DELETE FROM bills WHERE id = :billId")
    suspend fun deleteBill(billId: Long)

    @Query("DELETE FROM bills")
    suspend fun clearAllBills()
}

@Dao
interface SavingsGoalDao {
    @Transaction
    @Query("SELECT * FROM savings_goals WHERE ledgerId = :ledgerId ORDER BY isCompleted ASC, id ASC")
    fun observeGoalsWithContributions(ledgerId: String): Flow<List<GoalWithContributionsRelation>>

    @Query("SELECT * FROM savings_goals ORDER BY ledgerId ASC, id ASC")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM goal_contributions ORDER BY epochDay DESC, id DESC")
    suspend fun getAllContributionsOnce(): List<GoalContributionEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :goalId")
    suspend fun getGoalById(goalId: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContribution(contribution: GoalContributionEntity): Long

    @Query("DELETE FROM savings_goals WHERE id = :goalId")
    suspend fun deleteGoal(goalId: Long)

    @Query("DELETE FROM goal_contributions")
    suspend fun clearAllContributions()

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllGoals()
}

@Dao
interface RecurringRuleDao {
    @Query("SELECT * FROM recurring_rules WHERE ledgerId = :ledgerId ORDER BY isActive DESC, nextRunEpochDay ASC, id ASC")
    fun observeRulesByLedger(ledgerId: String): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE isActive = 1 AND nextRunEpochDay <= :epochDay ORDER BY nextRunEpochDay ASC, id ASC")
    suspend fun getActiveRulesDueOnOrBefore(epochDay: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules ORDER BY ledgerId ASC, id ASC")
    suspend fun getAllRulesOnce(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :ruleId")
    suspend fun getRuleById(ruleId: Long): RecurringRuleEntity?

    @Query("SELECT COUNT(*) FROM recurring_rules")
    suspend fun countRules(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: RecurringRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<RecurringRuleEntity>)

    @Query("UPDATE recurring_rules SET isActive = :isActive WHERE id = :ruleId")
    suspend fun setActive(ruleId: Long, isActive: Boolean)

    @Query("DELETE FROM recurring_rules WHERE id = :ruleId")
    suspend fun deleteRule(ruleId: Long)

    @Query("DELETE FROM recurring_rules")
    suspend fun clearAllRules()
}

@Dao
interface NetWorthSnapshotDao {
    @Query("SELECT * FROM net_worth_snapshots WHERE ledgerId = :ledgerId ORDER BY epochDay ASC")
    fun observeSnapshotsByLedger(ledgerId: String): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY ledgerId ASC, epochDay ASC")
    suspend fun getAllSnapshotsOnce(): List<NetWorthSnapshotEntity>

    @Query("SELECT COUNT(*) FROM net_worth_snapshots WHERE ledgerId = :ledgerId")
    suspend fun countSnapshotsForLedger(ledgerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(snapshot: NetWorthSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(snapshots: List<NetWorthSnapshotEntity>)

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun clearAllSnapshots()
}
