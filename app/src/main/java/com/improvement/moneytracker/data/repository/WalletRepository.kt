package com.improvement.moneytracker.data.repository

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.WalletDao
import com.improvement.moneytracker.data.local.toEntity
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.NetWorthCalculator
import com.improvement.moneytracker.domain.WalletWithBalance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface WalletRepository {
    fun observeWalletsWithBalance(): Flow<List<WalletWithBalance>>
    fun observeAllWallets(): Flow<List<WalletModel>>
    suspend fun upsertWallet(wallet: WalletModel): Long
    suspend fun archiveWallet(walletId: Long, archived: Boolean)
    suspend fun deleteWallet(walletId: Long)
    suspend fun reconcileWalletBalance(
        walletId: Long,
        targetBalanceMinor: Long,
        note: String = "Balance reconciliation"
    ): Long?
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WalletRepositoryImpl @Inject constructor(
    private val walletDao: WalletDao,
    private val transactionDao: TransactionDao,
    private val settingsDataStore: MoneySettingsDataStore
) : WalletRepository {

    override fun observeWalletsWithBalance(): Flow<List<WalletWithBalance>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val cycleKey = CalendarUtils.currentCycleKey(settings.budgetCycleStartDay)
            val cycleRange = CalendarUtils.cycleDateRange(cycleKey, settings.budgetCycleStartDay)
            combine(
                walletDao.observeActiveWallets(settings.activeLedgerId),
                transactionDao.observeTransactionsByLedger(settings.activeLedgerId)
            ) { walletEntities, txRelations ->
                val wallets = walletEntities.map { it.toModel() }
                val transactions = txRelations.map { it.toModel() }
                NetWorthCalculator.computeWalletBalances(
                    wallets = wallets,
                    transactions = transactions,
                    currentCycleRange = cycleRange
                )
            }
        }

    override fun observeAllWallets(): Flow<List<WalletModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            walletDao.observeAllWallets(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override suspend fun upsertWallet(wallet: WalletModel): Long = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        walletDao.upsertWallet(
            wallet.copy(
                ledgerId = settings.activeLedgerId,
                currencyCode = wallet.currencyCode.ifBlank { settings.currencyCode }
            ).toEntity()
        )
    }

    override suspend fun archiveWallet(walletId: Long, archived: Boolean) = withContext(Dispatchers.IO) {
        walletDao.setArchived(walletId, archived)
    }

    override suspend fun deleteWallet(walletId: Long) = withContext(Dispatchers.IO) {
        walletDao.deleteWallet(walletId)
    }

    override suspend fun reconcileWalletBalance(
        walletId: Long,
        targetBalanceMinor: Long,
        note: String
    ): Long? = withContext(Dispatchers.IO) {
        val currentBalances = observeWalletsWithBalance().first()
        val current = currentBalances.firstOrNull { it.wallet.id == walletId } ?: return@withContext null
        val delta = targetBalanceMinor - current.currentBalanceMinor
        if (delta == 0L) return@withContext null

        val settings = settingsDataStore.getSnapshotOnce()
        val adjustment = TransactionModel(
            ledgerId = settings.activeLedgerId,
            type = TransactionType.ADJUSTMENT,
            amountMinor = delta,
            walletId = walletId,
            epochDay = CalendarUtils.todayEpochDay(),
            timestampMillis = System.currentTimeMillis(),
            merchant = "Reconciliation",
            notes = note.trim().ifEmpty { "Balance reconciliation" },
            analysisSource = AnalysisSource.MANUAL
        )
        transactionDao.upsertTransactionWithDetails(
            entity = adjustment.toEntity(),
            splits = emptyList(),
            tagIds = emptyList()
        )
    }
}
