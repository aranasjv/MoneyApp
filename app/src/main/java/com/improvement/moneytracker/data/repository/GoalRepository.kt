package com.improvement.moneytracker.data.repository

import androidx.room.withTransaction
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.local.GoalContributionEntity
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.SavingsGoalDao
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.TransactionEntity
import com.improvement.moneytracker.data.local.toEntity
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.SavingsGoalProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

interface GoalRepository {
    fun observeGoalsProgress(): Flow<List<SavingsGoalProgress>>
    suspend fun upsertGoal(goal: SavingsGoalModel): Long
    suspend fun deleteGoal(goalId: Long)
    suspend fun addContribution(
        goalId: Long,
        amountMinor: Long,
        sourceWalletId: Long? = null,
        note: String = "",
        epochDay: Long = CalendarUtils.todayEpochDay()
    ): Long
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class GoalRepositoryImpl @Inject constructor(
    private val db: MoneyDatabase,
    private val savingsGoalDao: SavingsGoalDao,
    private val transactionDao: TransactionDao,
    private val settingsDataStore: MoneySettingsDataStore
) : GoalRepository {

    override fun observeGoalsProgress(): Flow<List<SavingsGoalProgress>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            val today = CalendarUtils.todayEpochDay()
            savingsGoalDao.observeGoalsWithContributions(ledgerId).map { relations ->
                relations.map { rel ->
                    val goal = rel.goal.toModel()
                    val remaining = (goal.targetAmountMinor - goal.savedAmountMinor).coerceAtLeast(0L)
                    val ratio = if (goal.targetAmountMinor > 0L) {
                        (goal.savedAmountMinor.toFloat() / goal.targetAmountMinor.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val monthlyPace = goal.targetEpochDay?.let { targetDay ->
                        if (remaining <= 0L) {
                            0L
                        } else {
                            val daysLeft = (targetDay - today).coerceAtLeast(1L)
                            val monthsLeft = ceil(daysLeft / 30.0).coerceAtLeast(1.0)
                            ceil(remaining / monthsLeft).toLong()
                        }
                    }
                    SavingsGoalProgress(
                        goal = goal,
                        remainingMinor = remaining,
                        progressRatio = ratio,
                        monthlyPaceNeededMinor = monthlyPace,
                        contributions = rel.contributions.sortedByDescending { it.epochDay }.map { it.toModel() }
                    )
                }
            }
        }

    override suspend fun upsertGoal(goal: SavingsGoalModel): Long = withContext(Dispatchers.IO) {
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        val completed = goal.targetAmountMinor > 0L && goal.savedAmountMinor >= goal.targetAmountMinor
        savingsGoalDao.upsertGoal(
            goal.copy(ledgerId = ledgerId, isCompleted = completed).toEntity()
        )
    }

    override suspend fun deleteGoal(goalId: Long) = withContext(Dispatchers.IO) {
        savingsGoalDao.deleteGoal(goalId)
    }

    override suspend fun addContribution(
        goalId: Long,
        amountMinor: Long,
        sourceWalletId: Long?,
        note: String,
        epochDay: Long
    ): Long = withContext(Dispatchers.IO) {
        require(amountMinor > 0L) { "Contribution amount must be positive." }
        db.withTransaction {
            val goal = savingsGoalDao.getGoalById(goalId)
                ?: error("Savings goal $goalId not found")

            val txId = if (sourceWalletId != null && goal.linkedWalletId != null && sourceWalletId != goal.linkedWalletId) {
                transactionDao.upsertTransactionWithDetails(
                    entity = TransactionEntity(
                        ledgerId = goal.ledgerId,
                        type = TransactionType.TRANSFER.name,
                        amountMinor = amountMinor,
                        walletId = sourceWalletId,
                        toWalletId = goal.linkedWalletId,
                        epochDay = epochDay,
                        timestampMillis = System.currentTimeMillis(),
                        merchant = goal.name,
                        notes = note.trim().ifEmpty { "Goal contribution" },
                        analysisSource = AnalysisSource.MANUAL.name,
                        goalId = goal.id
                    ),
                    splits = emptyList(),
                    tagIds = emptyList()
                )
            } else {
                null
            }

            val contributionId = savingsGoalDao.insertContribution(
                GoalContributionEntity(
                    goalId = goal.id,
                    transactionId = txId,
                    amountMinor = amountMinor,
                    epochDay = epochDay,
                    note = note.trim()
                )
            )

            val updatedSaved = goal.savedAmountMinor + amountMinor
            savingsGoalDao.upsertGoal(
                goal.copy(
                    savedAmountMinor = updatedSaved,
                    isCompleted = updatedSaved >= goal.targetAmountMinor
                )
            )
            contributionId
        }
    }
}
