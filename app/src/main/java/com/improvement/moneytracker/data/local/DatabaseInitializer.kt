package com.improvement.moneytracker.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single idempotent startup initializer responsible for seeding starter PH wallets,
 * categories, budgets, bills, goals, and realistic sample transactions when empty.
 */
@Singleton
class DatabaseInitializer @Inject constructor(
    private val db: MoneyDatabase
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
                initialized = true
            }
        }
    }
}
