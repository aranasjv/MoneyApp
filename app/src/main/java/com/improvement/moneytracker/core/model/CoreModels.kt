package com.improvement.moneytracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val DEFAULT_LEDGER_ID = "personal"
const val HOUSEHOLD_LEDGER_ID = "household"
const val DEFAULT_CURRENCY_CODE = "PHP"

@Serializable
enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    PINK("Pink")
}

@Serializable
enum class WalletType(val label: String) {
    CASH("Cash"),
    E_WALLET("E-Wallet"),
    BANK("Bank"),
    CREDIT_CARD("Credit Card"),
    SAVINGS_VAULT("Savings Vault")
}

@Serializable
enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
    REFUND("Refund"),
    ADJUSTMENT("Adjustment")
}

@Serializable
enum class CategoryType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income")
}

@Serializable
enum class BudgetGroup(val label: String) {
    NEEDS("Needs"),
    WANTS("Wants"),
    SAVINGS("Savings")
}

@Serializable
enum class BillStatus(val label: String) {
    UPCOMING("Upcoming"),
    DUE_SOON("Due Soon"),
    OVERDUE("Overdue"),
    PAID("Paid")
}

@Serializable
enum class BillFrequency(val label: String) {
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    YEARLY("Yearly")
}

@Serializable
enum class PayCycleMode(val label: String) {
    MONTHLY("Monthly"),
    SEMI_MONTHLY("Semi-Monthly (15th/30th)")
}

@Serializable
enum class RecurringFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    BI_WEEKLY("Bi-Weekly"),
    SEMI_MONTHLY("Semi-Monthly (15th & End)"),
    MONTHLY("Monthly")
}

@Serializable
enum class DailySpendStatus(val label: String) {
    NO_SPEND("No Spend"),
    ON_TRACK("On Track"),
    NEAR_LIMIT("Near Limit"),
    OVER_PACE("Over Pace"),
    NO_ACTIVITY("No Activity")
}

@Serializable
enum class InsightsRange(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Mo"),
    THREE_MONTHS("3M"),
    SIX_MONTHS("6M"),
    YTD("YTD")
}

@Serializable
enum class PlanSegment(val label: String) {
    WALLETS("Wallets"),
    BUDGETS("Budgets"),
    GOALS("Goals")
}

@Serializable
enum class InsightsSegment(val label: String) {
    SPENDING("Spending"),
    CALENDAR("Calendar"),
    TRENDS("Trends")
}

@Serializable
enum class AiProvider(val label: String) {
    GEMINI("Gemini (Vision + Coach)"),
    DEEPSEEK("DeepSeek (Coach)"),
    HYBRID("Hybrid (Gemini Vision + DeepSeek Coach)")
}

@Serializable
enum class AnalysisSource {
    GEMINI,
    DEEPSEEK,
    LOCAL,
    DEMO,
    MANUAL
}

@Immutable
@Serializable
data class LedgerSlot(
    val id: String,
    val label: String
)

@Immutable
@Serializable
data class WalletModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val type: WalletType = WalletType.CASH,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val initialBalanceMinor: Long = 0L,
    val creditLimitMinor: Long? = null,
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val includeInSafeToSpend: Boolean = true,
    val includeInNetWorth: Boolean = true,
    val iconKey: String = "wallet",
    val colorHex: String = "#006C51",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Immutable
@Serializable
data class CategoryModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val type: CategoryType = CategoryType.EXPENSE,
    val iconKey: String = "category",
    val colorHex: String = "#006C51",
    val budgetGroup: BudgetGroup = BudgetGroup.NEEDS,
    val isPreset: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Immutable
@Serializable
data class TransactionSplitModel(
    val id: Long = 0L,
    val transactionId: Long = 0L,
    val categoryId: Long,
    val amountMinor: Long,
    val memo: String = ""
)

@Immutable
@Serializable
data class TagModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val colorHex: String = "#64748B"
)

@Immutable
@Serializable
data class TransactionModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val linkedTransactionId: Long? = null,
    val epochDay: Long,
    val timestampMillis: Long,
    val merchant: String = "",
    val notes: String = "",
    val receiptPhotoPath: String? = null,
    val analysisSource: AnalysisSource = AnalysisSource.MANUAL,
    val billId: Long? = null,
    val goalId: Long? = null,
    val recurringRuleId: Long? = null,
    val isPending: Boolean = false,
    val isFavorite: Boolean = false,
    val splits: List<TransactionSplitModel> = emptyList(),
    val tags: List<TagModel> = emptyList()
)

@Immutable
@Serializable
data class BudgetModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val categoryId: Long? = null,
    val cycleKey: String,
    val limitMinor: Long,
    val rolloverEnabled: Boolean = false,
    val alertThresholdPct: Int = 80
)

@Immutable
@Serializable
data class BillModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val amountMinor: Long,
    val isVariableAmount: Boolean = false,
    val dueDayOfMonth: Int = 1,
    val frequency: BillFrequency = BillFrequency.MONTHLY,
    val walletId: Long,
    val categoryId: Long,
    val remindDaysBefore: Int = 3,
    val autoPost: Boolean = false,
    val lastPaidCycleKey: String? = null,
    val isActive: Boolean = true
)

@Immutable
@Serializable
data class SavingsGoalModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val targetAmountMinor: Long,
    val savedAmountMinor: Long = 0L,
    val targetEpochDay: Long? = null,
    val linkedWalletId: Long? = null,
    val iconKey: String = "savings",
    val colorHex: String = "#0891B2",
    val isCompleted: Boolean = false
)

@Immutable
@Serializable
data class GoalContributionModel(
    val id: Long = 0L,
    val goalId: Long,
    val transactionId: Long? = null,
    val amountMinor: Long,
    val epochDay: Long,
    val note: String = ""
)

@Immutable
@Serializable
data class RecurringRuleModel(
    val id: Long = 0L,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val title: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountMinor: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val frequency: RecurringFrequency = RecurringFrequency.MONTHLY,
    val nextRunEpochDay: Long,
    val endEpochDay: Long? = null,
    val autoPost: Boolean = true,
    val isActive: Boolean = true
)

@Immutable
@Serializable
data class NetWorthSnapshotModel(
    val epochDay: Long,
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val assetsMinor: Long,
    val liabilitiesMinor: Long,
    val netWorthMinor: Long
)

@Immutable
@Serializable
data class ReceiptLineItemDraft(
    val name: String,
    val quantity: Int = 1,
    val amountMinor: Long,
    val suggestedCategoryName: String = "",
    val isChecked: Boolean = true
)

@Immutable
@Serializable
data class ReceiptAnalysisResult(
    val merchant: String,
    val dateIso: String? = null,
    val totalAmountMinor: Long,
    val currency: String = DEFAULT_CURRENCY_CODE,
    val suggestedCategoryName: String = "",
    val lineItems: List<ReceiptLineItemDraft> = emptyList(),
    val confidenceNote: String = "",
    val source: AnalysisSource = AnalysisSource.MANUAL,
    val errorMessage: String? = null
)

@Immutable
@Serializable
data class BackupSettingsPayload(
    val themeMode: String = ThemeMode.LIGHT.name,
    val currencyCode: String = DEFAULT_CURRENCY_CODE,
    val budgetCycleStartDay: Int = 1,
    val payCycleMode: String = PayCycleMode.MONTHLY.name,
    val hideAmountsPrivacyMode: Boolean = false,
    val activeLedgerId: String = DEFAULT_LEDGER_ID,
    val billRemindersEnabled: Boolean = true,
    val overspendAlertsEnabled: Boolean = true,
    val dailyLogNudgeEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val aiProvider: String = AiProvider.HYBRID.name,
    val geminiModel: String = "gemini-2.5-flash",
    val deepseekModel: String = "deepseek-chat"
)

@Immutable
@Serializable
data class BackupPayload(
    val version: Int = 2,
    val exportedAtMillis: Long,
    val settings: BackupSettingsPayload = BackupSettingsPayload(),
    val wallets: List<WalletModel> = emptyList(),
    val categories: List<CategoryModel> = emptyList(),
    val tags: List<TagModel> = emptyList(),
    val transactions: List<TransactionModel> = emptyList(),
    val budgets: List<BudgetModel> = emptyList(),
    val bills: List<BillModel> = emptyList(),
    val savingsGoals: List<SavingsGoalModel> = emptyList(),
    val goalContributions: List<GoalContributionModel> = emptyList(),
    val recurringRules: List<RecurringRuleModel> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotModel> = emptyList()
)
