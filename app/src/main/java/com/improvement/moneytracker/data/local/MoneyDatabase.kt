package com.improvement.moneytracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSplitEntity::class,
        TagEntity::class,
        TransactionTagCrossRef::class,
        BudgetEntity::class,
        BillEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        RecurringRuleEntity::class,
        NetWorthSnapshotEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MoneyDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun tagDao(): TagDao
    abstract fun budgetDao(): BudgetDao
    abstract fun billDao(): BillDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun netWorthSnapshotDao(): NetWorthSnapshotDao

    companion object {
        @Volatile
        private var instance: MoneyDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN recurringRuleId INTEGER DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_recurringRuleId ON transactions(recurringRuleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ledgerId TEXT NOT NULL DEFAULT 'personal',
                        title TEXT NOT NULL,
                        type TEXT NOT NULL,
                        amountMinor INTEGER NOT NULL,
                        walletId INTEGER NOT NULL,
                        toWalletId INTEGER,
                        categoryId INTEGER,
                        frequency TEXT NOT NULL,
                        nextRunEpochDay INTEGER NOT NULL,
                        endEpochDay INTEGER,
                        autoPost INTEGER NOT NULL,
                        isActive INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_ledgerId ON recurring_rules(ledgerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_nextRunEpochDay ON recurring_rules(nextRunEpochDay)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_isActive ON recurring_rules(isActive)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS net_worth_snapshots (
                        epochDay INTEGER NOT NULL,
                        ledgerId TEXT NOT NULL DEFAULT 'personal',
                        assetsMinor INTEGER NOT NULL,
                        liabilitiesMinor INTEGER NOT NULL,
                        netWorthMinor INTEGER NOT NULL,
                        PRIMARY KEY(epochDay, ledgerId)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_net_worth_snapshots_ledgerId ON net_worth_snapshots(ledgerId)")
            }
        }

        fun getInstance(context: Context): MoneyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoneyDatabase::class.java,
                    "moneytracker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
