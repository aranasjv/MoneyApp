package com.improvement.moneytracker.domain.usecase

import com.improvement.moneytracker.core.datastore.BackupFileGateway
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.BackupPayload
import com.improvement.moneytracker.core.model.BackupSettingsPayload
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.toModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportBackupUseCase @Inject constructor(
    private val db: MoneyDatabase,
    private val settingsDataStore: MoneySettingsDataStore,
    private val fileGateway: BackupFileGateway,
    private val json: Json
) {
    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val wallets = db.walletDao().getAllWalletsOnce().map { it.toModel() }
        val categories = db.categoryDao().getAllCategoriesOnce().map { it.toModel() }
        val tags = db.tagDao().getAllTagsOnce().map { it.toModel() }
        val transactions = db.transactionDao().getAllTransactionsOnce().map { it.toModel() }
        val budgets = db.budgetDao().getAllBudgetsOnce().map { it.toModel() }
        val bills = db.billDao().getAllBillsOnce().map { it.toModel() }
        val goals = db.savingsGoalDao().getAllGoalsOnce().map { it.toModel() }
        val contributions = db.savingsGoalDao().getAllContributionsOnce().map { it.toModel() }
        val recurringRules = db.recurringRuleDao().getAllRulesOnce().map { it.toModel() }
        val snapshots = db.netWorthSnapshotDao().getAllSnapshotsOnce().map { it.toModel() }

        val payload = BackupPayload(
            version = 2,
            exportedAtMillis = System.currentTimeMillis(),
            settings = BackupSettingsPayload(
                themeMode = settings.themeMode.name,
                currencyCode = settings.currencyCode,
                budgetCycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode.name,
                hideAmountsPrivacyMode = settings.hideAmountsPrivacyMode,
                activeLedgerId = settings.activeLedgerId,
                billRemindersEnabled = settings.billRemindersEnabled,
                overspendAlertsEnabled = settings.overspendAlertsEnabled,
                dailyLogNudgeEnabled = settings.dailyLogNudgeEnabled,
                biometricLockEnabled = settings.biometricLockEnabled,
                aiProvider = settings.aiProvider.name,
                geminiModel = settings.geminiModel,
                deepseekModel = settings.deepseekModel
            ),
            wallets = wallets,
            categories = categories,
            tags = tags,
            transactions = transactions,
            budgets = budgets,
            bills = bills,
            savingsGoals = goals,
            goalContributions = contributions,
            recurringRules = recurringRules,
            netWorthSnapshots = snapshots
        )
        json.encodeToString(payload)
    }

    suspend operator fun invoke(destinationUriString: String): Result<String> {
        return runCatching {
            val content = buildBackupJson()
            fileGateway.writeUtf8(destinationUriString, content).getOrThrow()
            "Full local JSON backup exported"
        }
    }
}
