package com.improvement.moneytracker.core.datastore

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.improvement.moneytracker.BuildConfig
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.HOUSEHOLD_LEDGER_ID
import com.improvement.moneytracker.core.model.LedgerSlot
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.moneySettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "moneytracker_settings"
)

@Immutable
data class MoneySettingsSnapshot(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val budgetCycleStartDay: Int = 1,
    val payCycleMode: PayCycleMode = PayCycleMode.MONTHLY,
    val hideAmountsPrivacyMode: Boolean = false,
    val activeLedgerId: String = DEFAULT_LEDGER_ID,
    val billRemindersEnabled: Boolean = true,
    val overspendAlertsEnabled: Boolean = true,
    val dailyLogNudgeEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val aiProvider: AiProvider = AiProvider.HYBRID,
    val geminiModel: String = MoneySettingsDataStore.DEFAULT_GEMINI_MODEL,
    val deepseekModel: String = MoneySettingsDataStore.DEFAULT_DEEPSEEK_MODEL
)

@Singleton
class MoneySettingsDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val encryptedApiKeyStore: EncryptedApiKeyStore
) {
    private val dataStore = context.applicationContext.moneySettingsDataStore

    val settingsFlow: Flow<MoneySettingsSnapshot> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs -> mapPreferencesToSnapshot(prefs) }

    val activeLedgerIdFlow: Flow<String> = settingsFlow.map { it.activeLedgerId }

    val themeModeFlow: Flow<ThemeMode> = settingsFlow.map { it.themeMode }

    suspend fun getSnapshotOnce(): MoneySettingsSnapshot = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setCurrencyCode(currencyCode: String) {
        val clean = currencyCode.trim().uppercase().ifEmpty { DEFAULT_CURRENCY_CODE }
        dataStore.edit { it[KEY_CURRENCY_CODE] = clean }
    }

    suspend fun setBudgetCycleStartDay(day: Int) {
        dataStore.edit { it[KEY_CYCLE_START_DAY] = day.coerceIn(1, 28) }
    }

    suspend fun setPayCycleMode(mode: PayCycleMode) {
        dataStore.edit { it[KEY_PAY_CYCLE_MODE] = mode.name }
    }

    suspend fun setHideAmountsPrivacyMode(hidden: Boolean) {
        dataStore.edit { it[KEY_PRIVACY_MASK] = hidden }
    }

    suspend fun toggleHideAmountsPrivacyMode(): Boolean {
        var next = false
        dataStore.edit { prefs ->
            next = !(prefs[KEY_PRIVACY_MASK] ?: false)
            prefs[KEY_PRIVACY_MASK] = next
        }
        return next
    }

    suspend fun setActiveLedgerId(ledgerId: String) {
        val normalized = normalizeLedgerId(ledgerId)
        dataStore.edit { it[KEY_ACTIVE_LEDGER_ID] = normalized }
    }

    suspend fun setBillRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BILL_REMINDERS] = enabled }
    }

    suspend fun setOverspendAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_OVERSPEND_ALERTS] = enabled }
    }

    suspend fun setDailyLogNudgeEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_DAILY_NUDGE] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setAiProvider(provider: AiProvider) {
        dataStore.edit { it[KEY_AI_PROVIDER] = provider.name }
    }

    suspend fun setGeminiModel(model: String) {
        dataStore.edit { it[KEY_GEMINI_MODEL] = model.trim().ifEmpty { DEFAULT_GEMINI_MODEL } }
    }

    suspend fun setDeepseekModel(model: String) {
        dataStore.edit { it[KEY_DEEPSEEK_MODEL] = model.trim().ifEmpty { DEFAULT_DEEPSEEK_MODEL } }
    }

    suspend fun getGeminiApiKey(): String {
        val stored = encryptedApiKeyStore.getApiKey(EncryptedApiKeyStore.KEY_GEMINI_API)
        if (stored.isNotBlank()) return stored
        return if (encryptedApiKeyStore.hasStoredKey(EncryptedApiKeyStore.KEY_GEMINI_API)) {
            ""
        } else {
            BuildConfig.GEMINI_API_KEY.trim()
        }
    }

    suspend fun saveGeminiApiKey(apiKey: String) {
        encryptedApiKeyStore.saveApiKey(EncryptedApiKeyStore.KEY_GEMINI_API, apiKey)
    }

    suspend fun getDeepseekApiKey(): String {
        val stored = encryptedApiKeyStore.getApiKey(EncryptedApiKeyStore.KEY_DEEPSEEK_API)
        if (stored.isNotBlank()) return stored
        return if (encryptedApiKeyStore.hasStoredKey(EncryptedApiKeyStore.KEY_DEEPSEEK_API)) {
            ""
        } else {
            BuildConfig.DEEPSEEK_API_KEY.trim()
        }
    }

    suspend fun saveDeepseekApiKey(apiKey: String) {
        encryptedApiKeyStore.saveApiKey(EncryptedApiKeyStore.KEY_DEEPSEEK_API, apiKey)
    }

    private fun mapPreferencesToSnapshot(prefs: Preferences): MoneySettingsSnapshot {
        val theme = runCatching {
            ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.LIGHT.name)
        }.getOrDefault(ThemeMode.LIGHT)

        val payCycleMode = runCatching {
            PayCycleMode.valueOf(prefs[KEY_PAY_CYCLE_MODE] ?: PayCycleMode.MONTHLY.name)
        }.getOrDefault(PayCycleMode.MONTHLY)

        val aiProvider = runCatching {
            AiProvider.valueOf(prefs[KEY_AI_PROVIDER] ?: AiProvider.HYBRID.name)
        }.getOrDefault(AiProvider.HYBRID)

        return MoneySettingsSnapshot(
            themeMode = theme,
            currencyCode = prefs[KEY_CURRENCY_CODE]?.takeIf { it.isNotBlank() } ?: DEFAULT_CURRENCY_CODE,
            budgetCycleStartDay = (prefs[KEY_CYCLE_START_DAY] ?: 1).coerceIn(1, 28),
            payCycleMode = payCycleMode,
            hideAmountsPrivacyMode = prefs[KEY_PRIVACY_MASK] ?: false,
            activeLedgerId = normalizeLedgerId(prefs[KEY_ACTIVE_LEDGER_ID] ?: DEFAULT_LEDGER_ID),
            billRemindersEnabled = prefs[KEY_BILL_REMINDERS] ?: true,
            overspendAlertsEnabled = prefs[KEY_OVERSPEND_ALERTS] ?: true,
            dailyLogNudgeEnabled = prefs[KEY_DAILY_NUDGE] ?: false,
            biometricLockEnabled = prefs[KEY_BIOMETRIC_LOCK] ?: false,
            aiProvider = aiProvider,
            geminiModel = prefs[KEY_GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: DEFAULT_GEMINI_MODEL,
            deepseekModel = prefs[KEY_DEEPSEEK_MODEL]?.takeIf { it.isNotBlank() } ?: DEFAULT_DEEPSEEK_MODEL
        )
    }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_DEEPSEEK_MODEL = "deepseek-chat"

        val AVAILABLE_LEDGER_SLOTS = listOf(
            LedgerSlot(DEFAULT_LEDGER_ID, "Personal"),
            LedgerSlot(HOUSEHOLD_LEDGER_ID, "Household")
        )

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_CURRENCY_CODE = stringPreferencesKey("currency_code")
        private val KEY_CYCLE_START_DAY = intPreferencesKey("budget_cycle_start_day")
        private val KEY_PAY_CYCLE_MODE = stringPreferencesKey("pay_cycle_mode")
        private val KEY_PRIVACY_MASK = booleanPreferencesKey("hide_amounts_privacy_mode")
        private val KEY_ACTIVE_LEDGER_ID = stringPreferencesKey("active_ledger_id")
        private val KEY_BILL_REMINDERS = booleanPreferencesKey("bill_reminders_enabled")
        private val KEY_OVERSPEND_ALERTS = booleanPreferencesKey("overspend_alerts_enabled")
        private val KEY_DAILY_NUDGE = booleanPreferencesKey("daily_log_nudge_enabled")
        private val KEY_BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        private val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")
        private val KEY_GEMINI_MODEL = stringPreferencesKey("gemini_model")
        private val KEY_DEEPSEEK_MODEL = stringPreferencesKey("deepseek_model")

        fun normalizeLedgerId(raw: String): String = when (raw.trim().lowercase()) {
            "", "you", "personal", "default" -> DEFAULT_LEDGER_ID
            "household", "partner", "family" -> HOUSEHOLD_LEDGER_ID
            else -> raw.trim().lowercase()
        }
    }
}
