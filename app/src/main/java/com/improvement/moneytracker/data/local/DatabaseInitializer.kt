package com.improvement.moneytracker.data.local

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.data.media.ReceiptPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single idempotent startup initializer responsible for seeding starter PH wallets,
 * categories, budgets, bills, goals, recurring rules, and net worth snapshots,
 * plus ensuring newly selected ledger slots (e.g. "household") are seeded.
 */
@Singleton
class DatabaseInitializer @Inject constructor(
    private val db: MoneyDatabase,
    private val settingsDataStore: MoneySettingsDataStore,
    private val receiptPhotoStorage: ReceiptPhotoStorage
) {
    private val mutex = Mutex()

    @Volatile
    private var initialized = false

    suspend fun ensureInitialized() {
        if (initialized) return
        mutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                DatabaseSeeder.seedIfEmpty(db)
                val activeLedger = settingsDataStore.getSnapshotOnce().activeLedgerId
                DatabaseSeeder.seedLedgerIfEmpty(db, activeLedger)
                receiptPhotoStorage.cleanupStaleCaptures()
                initialized = true
            }
        }
    }

    suspend fun ensureLedgerSeeded(ledgerId: String) {
        val normalized = MoneySettingsDataStore.normalizeLedgerId(ledgerId)
        mutex.withLock {
            withContext(Dispatchers.IO) {
                DatabaseSeeder.seedLedgerIfEmpty(db, normalized)
            }
        }
    }
}
