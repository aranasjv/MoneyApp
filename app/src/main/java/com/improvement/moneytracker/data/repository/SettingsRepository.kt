package com.improvement.moneytracker.data.repository

import com.improvement.moneytracker.core.datastore.EncryptedApiKeyStore
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.network.DeepSeekCoachClient
import com.improvement.moneytracker.core.network.GeminiVisionClient
import com.improvement.moneytracker.data.local.DatabaseInitializer
import com.improvement.moneytracker.domain.usecase.ExportBackupUseCase
import com.improvement.moneytracker.domain.usecase.ExportCsvUseCase
import com.improvement.moneytracker.domain.usecase.RestoreBackupUseCase
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface SettingsRepository {
    val settingsFlow: Flow<MoneySettingsSnapshot>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setCurrencyCode(currencyCode: String)
    suspend fun setBudgetCycleStartDay(day: Int)
    suspend fun setPayCycleMode(mode: PayCycleMode)
    suspend fun setHideAmountsPrivacyMode(hidden: Boolean)
    suspend fun toggleHideAmountsPrivacyMode(): Boolean
    suspend fun setActiveLedgerId(ledgerId: String)
    suspend fun setBillRemindersEnabled(enabled: Boolean)
    suspend fun setOverspendAlertsEnabled(enabled: Boolean)
    suspend fun setDailyLogNudgeEnabled(enabled: Boolean)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setAiProvider(provider: AiProvider)
    suspend fun setGeminiSettings(apiKey: String, model: String)
    suspend fun setDeepseekSettings(apiKey: String, model: String)
    suspend fun getGeminiApiKey(): String
    suspend fun getDeepseekApiKey(): String
    suspend fun testGeminiApiKey(apiKey: String, model: String): Result<String>
    suspend fun testDeepseekApiKey(apiKey: String, model: String): Result<String>
    suspend fun hasPin(): Boolean
    suspend fun savePin(pin: String)
    suspend fun verifyPin(pin: String): Boolean
    suspend fun clearPin()
    suspend fun exportBackup(destinationUriString: String): Result<String>
    suspend fun restoreBackup(sourceUriString: String): Result<String>
    suspend fun exportCsv(destinationUriString: String): Result<String>
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val settingsDataStore: MoneySettingsDataStore,
    private val encryptedApiKeyStore: EncryptedApiKeyStore,
    private val databaseInitializer: DatabaseInitializer,
    private val geminiVisionClient: GeminiVisionClient,
    private val deepSeekCoachClient: DeepSeekCoachClient,
    private val exportBackupUseCase: ExportBackupUseCase,
    private val restoreBackupUseCase: RestoreBackupUseCase,
    private val exportCsvUseCase: ExportCsvUseCase
) : SettingsRepository {

    override val settingsFlow: Flow<MoneySettingsSnapshot> = settingsDataStore.settingsFlow

    override suspend fun setThemeMode(mode: ThemeMode) = settingsDataStore.setThemeMode(mode)

    override suspend fun setCurrencyCode(currencyCode: String) =
        settingsDataStore.setCurrencyCode(currencyCode)

    override suspend fun setBudgetCycleStartDay(day: Int) =
        settingsDataStore.setBudgetCycleStartDay(day)

    override suspend fun setPayCycleMode(mode: PayCycleMode) =
        settingsDataStore.setPayCycleMode(mode)

    override suspend fun setHideAmountsPrivacyMode(hidden: Boolean) =
        settingsDataStore.setHideAmountsPrivacyMode(hidden)

    override suspend fun toggleHideAmountsPrivacyMode(): Boolean =
        settingsDataStore.toggleHideAmountsPrivacyMode()

    override suspend fun setActiveLedgerId(ledgerId: String) {
        val normalized = MoneySettingsDataStore.normalizeLedgerId(ledgerId)
        databaseInitializer.ensureLedgerSeeded(normalized)
        settingsDataStore.setActiveLedgerId(normalized)
    }

    override suspend fun setBillRemindersEnabled(enabled: Boolean) =
        settingsDataStore.setBillRemindersEnabled(enabled)

    override suspend fun setOverspendAlertsEnabled(enabled: Boolean) =
        settingsDataStore.setOverspendAlertsEnabled(enabled)

    override suspend fun setDailyLogNudgeEnabled(enabled: Boolean) =
        settingsDataStore.setDailyLogNudgeEnabled(enabled)

    override suspend fun setBiometricLockEnabled(enabled: Boolean) =
        settingsDataStore.setBiometricLockEnabled(enabled)

    override suspend fun setAiProvider(provider: AiProvider) =
        settingsDataStore.setAiProvider(provider)

    override suspend fun setGeminiSettings(apiKey: String, model: String) {
        settingsDataStore.saveGeminiApiKey(apiKey)
        settingsDataStore.setGeminiModel(model)
    }

    override suspend fun setDeepseekSettings(apiKey: String, model: String) {
        settingsDataStore.saveDeepseekApiKey(apiKey)
        settingsDataStore.setDeepseekModel(model)
    }

    override suspend fun getGeminiApiKey(): String = settingsDataStore.getGeminiApiKey()

    override suspend fun getDeepseekApiKey(): String = settingsDataStore.getDeepseekApiKey()

    override suspend fun testGeminiApiKey(apiKey: String, model: String): Result<String> =
        geminiVisionClient.testApiKey(apiKey, model)

    override suspend fun testDeepseekApiKey(apiKey: String, model: String): Result<String> =
        deepSeekCoachClient.testApiKey(apiKey, model)

    override suspend fun hasPin(): Boolean = encryptedApiKeyStore.hasPin()

    override suspend fun savePin(pin: String) = encryptedApiKeyStore.savePin(pin)

    override suspend fun verifyPin(pin: String): Boolean = encryptedApiKeyStore.verifyPin(pin)

    override suspend fun clearPin() = encryptedApiKeyStore.clearPin()

    override suspend fun exportBackup(destinationUriString: String): Result<String> =
        exportBackupUseCase(destinationUriString)

    override suspend fun restoreBackup(sourceUriString: String): Result<String> =
        restoreBackupUseCase(sourceUriString)

    override suspend fun exportCsv(destinationUriString: String): Result<String> =
        exportCsvUseCase(destinationUriString)
}
