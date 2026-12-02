package com.improvement.moneytracker.data.repository

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.RecurringRuleModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.data.local.RecurringRuleDao
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.toEntity
import com.improvement.moneytracker.data.local.toModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface RecurringRuleRepository {
    fun observeRecurringRules(): Flow<List<RecurringRuleModel>>
    fun observePendingRecurringTransactions(): Flow<List<TransactionModel>>
    suspend fun upsertRule(rule: RecurringRuleModel): Long
    suspend fun setRuleActive(ruleId: Long, isActive: Boolean)
    suspend fun deleteRule(ruleId: Long)
    suspend fun approvePendingTransaction(transactionId: Long)
    suspend fun dismissPendingTransaction(transactionId: Long)
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RecurringRuleRepositoryImpl @Inject constructor(
    private val recurringRuleDao: RecurringRuleDao,
    private val transactionDao: TransactionDao,
    private val settingsDataStore: MoneySettingsDataStore
) : RecurringRuleRepository {

    override fun observeRecurringRules(): Flow<List<RecurringRuleModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            recurringRuleDao.observeRulesByLedger(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override fun observePendingRecurringTransactions(): Flow<List<TransactionModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            transactionDao.observePendingTransactionsByLedger(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override suspend fun upsertRule(rule: RecurringRuleModel): Long = withContext(Dispatchers.IO) {
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        recurringRuleDao.upsertRule(rule.copy(ledgerId = ledgerId).toEntity())
    }

    override suspend fun setRuleActive(ruleId: Long, isActive: Boolean) = withContext(Dispatchers.IO) {
        recurringRuleDao.setActive(ruleId, isActive)
    }

    override suspend fun deleteRule(ruleId: Long) = withContext(Dispatchers.IO) {
        recurringRuleDao.deleteRule(ruleId)
    }

    override suspend fun approvePendingTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        transactionDao.approvePendingTransaction(transactionId)
    }

    override suspend fun dismissPendingTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        transactionDao.deleteTransaction(transactionId)
    }
}
