package com.improvement.moneytracker.di

import android.content.Context
import com.improvement.moneytracker.core.datastore.AndroidBackupFileGateway
import com.improvement.moneytracker.core.datastore.BackupFileGateway
import com.improvement.moneytracker.data.local.BillDao
import com.improvement.moneytracker.data.local.BudgetDao
import com.improvement.moneytracker.data.local.CategoryDao
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.NetWorthSnapshotDao
import com.improvement.moneytracker.data.local.RecurringRuleDao
import com.improvement.moneytracker.data.local.SavingsGoalDao
import com.improvement.moneytracker.data.local.TagDao
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.WalletDao
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.BudgetBillRepositoryImpl
import com.improvement.moneytracker.data.repository.GoalRepository
import com.improvement.moneytracker.data.repository.GoalRepositoryImpl
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.InsightsRepositoryImpl
import com.improvement.moneytracker.data.repository.RecurringRuleRepository
import com.improvement.moneytracker.data.repository.RecurringRuleRepositoryImpl
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.SettingsRepositoryImpl
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.TransactionRepositoryImpl
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.data.repository.WalletRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppProvideModule {

    @Provides
    @Singleton
    fun provideMoneyDatabase(@ApplicationContext context: Context): MoneyDatabase =
        MoneyDatabase.getInstance(context)

    @Provides
    fun provideWalletDao(db: MoneyDatabase): WalletDao = db.walletDao()

    @Provides
    fun provideCategoryDao(db: MoneyDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: MoneyDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideTagDao(db: MoneyDatabase): TagDao = db.tagDao()

    @Provides
    fun provideBudgetDao(db: MoneyDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideBillDao(db: MoneyDatabase): BillDao = db.billDao()

    @Provides
    fun provideSavingsGoalDao(db: MoneyDatabase): SavingsGoalDao = db.savingsGoalDao()

    @Provides
    fun provideRecurringRuleDao(db: MoneyDatabase): RecurringRuleDao = db.recurringRuleDao()

    @Provides
    fun provideNetWorthSnapshotDao(db: MoneyDatabase): NetWorthSnapshotDao = db.netWorthSnapshotDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        explicitNulls = false
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindModule {

    @Binds
    @Singleton
    abstract fun bindBackupFileGateway(impl: AndroidBackupFileGateway): BackupFileGateway

    @Binds
    @Singleton
    abstract fun bindWalletRepository(impl: WalletRepositoryImpl): WalletRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindBudgetBillRepository(impl: BudgetBillRepositoryImpl): BudgetBillRepository

    @Binds
    @Singleton
    abstract fun bindGoalRepository(impl: GoalRepositoryImpl): GoalRepository

    @Binds
    @Singleton
    abstract fun bindInsightsRepository(impl: InsightsRepositoryImpl): InsightsRepository

    @Binds
    @Singleton
    abstract fun bindRecurringRuleRepository(impl: RecurringRuleRepositoryImpl): RecurringRuleRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
