package com.improvement.moneytracker.data.repository

import androidx.room.withTransaction
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.local.BillDao
import com.improvement.moneytracker.data.local.BudgetDao
import com.improvement.moneytracker.data.local.BudgetEntity
import com.improvement.moneytracker.data.local.CategoryDao
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.TransactionEntity
import com.improvement.moneytracker.data.local.toEntity
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.domain.AutoBudgetAllocationItem
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CashflowAggregator
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface BudgetBillRepository {
    fun observeBudgetsForCurrentCycle(): Flow<List<BudgetModel>>
    fun observeBudgetProgressForCurrentCycle(): Flow<List<CategoryBudgetProgress>>
    fun observeBillsWithStatus(): Flow<List<BillWithComputedStatus>>
    suspend fun upsertBudget(budget: BudgetModel): Long
    suspend fun deleteBudget(budgetId: Long)
    suspend fun applyAutoBudgetAllocation(
        monthlyNetIncomeMinor: Long,
        allocations: List<AutoBudgetAllocationItem>
    )
    suspend fun upsertBill(bill: BillModel): Long
    suspend fun deleteBill(billId: Long)
    suspend fun markBillPaid(
        billId: Long,
        walletIdOverride: Long? = null,
        amountMinorOverride: Long? = null,
        epochDay: Long = CalendarUtils.todayEpochDay()
    ): Long?
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class BudgetBillRepositoryImpl @Inject constructor(
    private val db: MoneyDatabase,
    private val budgetDao: BudgetDao,
    private val billDao: BillDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val settingsDataStore: MoneySettingsDataStore
) : BudgetBillRepository {

    override fun observeBudgetsForCurrentCycle(): Flow<List<BudgetModel>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val cycleKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            budgetDao.observeBudgetsForCycle(settings.activeLedgerId, cycleKey)
                .map { list -> list.map { it.toModel() } }
        }

    override fun observeBudgetProgressForCurrentCycle(): Flow<List<CategoryBudgetProgress>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val cycleKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            val cycleRange = CalendarUtils.cycleDateRange(
                cycleKey = cycleKey,
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            val prevCycleKey = CalendarUtils.previousCycleKey(cycleKey, settings.payCycleMode)
            val prevCycleRange = CalendarUtils.cycleDateRange(
                cycleKey = prevCycleKey,
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            combine(
                budgetDao.observeBudgetsForCycle(settings.activeLedgerId, cycleKey),
                budgetDao.observeBudgetsForCycle(settings.activeLedgerId, prevCycleKey),
                categoryDao.observeAllCategories(settings.activeLedgerId),
                transactionDao.observeTransactionsByLedger(settings.activeLedgerId)
            ) { budgets, prevBudgets, categories, transactions ->
                CashflowAggregator.computeBudgetProgress(
                    budgets = budgets.map { it.toModel() },
                    categories = categories.map { it.toModel() },
                    transactions = transactions.map { it.toModel() },
                    cycleRange = cycleRange,
                    previousCycleBudgets = prevBudgets.map { it.toModel() },
                    previousCycleRange = prevCycleRange
                )
            }
        }

    override fun observeBillsWithStatus(): Flow<List<BillWithComputedStatus>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val today = CalendarUtils.todayEpochDay()
            val cycleKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                todayEpochDay = today,
                payCycleMode = settings.payCycleMode
            )
            billDao.observeBillsByLedger(settings.activeLedgerId).map { entities ->
                entities.map { entity ->
                    val model = entity.toModel()
                    val (status, dueEpochDay) = CalendarUtils.evaluateBillStatus(
                        bill = model,
                        currentCycleKey = cycleKey,
                        cycleStartDay = settings.budgetCycleStartDay,
                        todayEpochDay = today,
                        payCycleMode = settings.payCycleMode
                    )
                    BillWithComputedStatus(
                        bill = model,
                        status = status,
                        dueEpochDay = dueEpochDay,
                        daysUntilDue = dueEpochDay - today
                    )
                }
            }
        }

    override suspend fun upsertBudget(budget: BudgetModel): Long = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val cycleKey = budget.cycleKey.ifBlank {
            CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
        }
        val existing = if (budget.id == 0L) {
            budgetDao.findBudget(settings.activeLedgerId, cycleKey, budget.categoryId)
        } else null
        val targetId = existing?.id ?: budget.id
        budgetDao.upsertBudget(
            budget.copy(
                id = targetId,
                ledgerId = settings.activeLedgerId,
                cycleKey = cycleKey
            ).toEntity()
        )
    }

    override suspend fun deleteBudget(budgetId: Long) = withContext(Dispatchers.IO) {
        budgetDao.deleteBudget(budgetId)
    }

    override suspend fun applyAutoBudgetAllocation(
        monthlyNetIncomeMinor: Long,
        allocations: List<AutoBudgetAllocationItem>
    ) = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val ledgerId = settings.activeLedgerId
        val cycleKey = CalendarUtils.currentCycleKey(
            cycleStartDay = settings.budgetCycleStartDay,
            payCycleMode = settings.payCycleMode
        )
        db.withTransaction {
            val existingOverall = budgetDao.findBudget(ledgerId, cycleKey, null)
            budgetDao.upsertBudget(
                BudgetEntity(
                    id = existingOverall?.id ?: 0L,
                    ledgerId = ledgerId,
                    categoryId = null,
                    cycleKey = cycleKey,
                    limitMinor = monthlyNetIncomeMinor.coerceAtLeast(0L),
                    rolloverEnabled = existingOverall?.rolloverEnabled ?: false,
                    alertThresholdPct = existingOverall?.alertThresholdPct ?: 80
                )
            )
            budgetDao.clearCategoryBudgetsForCycle(ledgerId, cycleKey)
            val categoryEntities = allocations.map { item ->
                BudgetEntity(
                    ledgerId = ledgerId,
                    categoryId = item.categoryId,
                    cycleKey = cycleKey,
                    limitMinor = item.suggestedLimitMinor.coerceAtLeast(0L),
                    rolloverEnabled = false,
                    alertThresholdPct = 80
                )
            }
            if (categoryEntities.isNotEmpty()) {
                budgetDao.upsertAll(categoryEntities)
            }
        }
    }

    override suspend fun upsertBill(bill: BillModel): Long = withContext(Dispatchers.IO) {
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        billDao.upsertBill(bill.copy(ledgerId = ledgerId).toEntity())
    }

    override suspend fun deleteBill(billId: Long) = withContext(Dispatchers.IO) {
        billDao.deleteBill(billId)
    }

    override suspend fun markBillPaid(
        billId: Long,
        walletIdOverride: Long?,
        amountMinorOverride: Long?,
        epochDay: Long
    ): Long? = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val cycleKey = CalendarUtils.currentCycleKey(
            cycleStartDay = settings.budgetCycleStartDay,
            todayEpochDay = epochDay,
            payCycleMode = settings.payCycleMode
        )
        val bill = billDao.getBillById(billId) ?: return@withContext null

        db.withTransaction {
            val txId = transactionDao.upsertTransactionWithDetails(
                entity = TransactionEntity(
                    ledgerId = bill.ledgerId,
                    type = TransactionType.EXPENSE.name,
                    amountMinor = (amountMinorOverride ?: bill.amountMinor).coerceAtLeast(0L),
                    walletId = walletIdOverride ?: bill.walletId,
                    categoryId = bill.categoryId,
                    epochDay = epochDay,
                    timestampMillis = System.currentTimeMillis(),
                    merchant = bill.name,
                    notes = "Bill payment ($cycleKey)",
                    analysisSource = AnalysisSource.MANUAL.name,
                    billId = bill.id
                ),
                splits = emptyList(),
                tagIds = emptyList()
            )
            billDao.markPaidForCycle(bill.id, cycleKey)
            txId
        }
    }
}
