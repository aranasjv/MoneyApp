package com.improvement.moneytracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.DEFAULT_LEDGER_ID
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletType

@Entity(
    tableName = "wallets",
    indices = [Index("ledgerId"), Index("sortOrder")]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val type: String = WalletType.CASH.name,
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

@Entity(
    tableName = "categories",
    indices = [Index("ledgerId"), Index("type"), Index("sortOrder")]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val type: String = CategoryType.EXPENSE.name,
    val iconKey: String = "category",
    val colorHex: String = "#006C51",
    val budgetGroup: String = BudgetGroup.NEEDS.name,
    val isPreset: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("ledgerId"),
        Index("epochDay"),
        Index("walletId"),
        Index("toWalletId"),
        Index("categoryId"),
        Index("type"),
        Index("isFavorite"),
        Index("recurringRuleId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val type: String = TransactionType.EXPENSE.name,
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
    val analysisSource: String = AnalysisSource.MANUAL.name,
    val billId: Long? = null,
    val goalId: Long? = null,
    @ColumnInfo(defaultValue = "NULL")
    val recurringRuleId: Long? = null,
    val isPending: Boolean = false,
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "transaction_splits",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("transactionId"), Index("categoryId")]
)
data class TransactionSplitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val transactionId: Long,
    val categoryId: Long,
    val amountMinor: Long,
    val memo: String = ""
)

@Entity(
    tableName = "tags",
    indices = [Index("ledgerId"), Index(value = ["ledgerId", "name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val colorHex: String = "#64748B"
)

@Entity(
    tableName = "transaction_tags",
    primaryKeys = ["transactionId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId"), Index("tagId")]
)
data class TransactionTagCrossRef(
    val transactionId: Long,
    val tagId: Long
)

@Entity(
    tableName = "budgets",
    indices = [Index("ledgerId"), Index("cycleKey"), Index("categoryId")]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val categoryId: Long? = null,
    val cycleKey: String,
    val limitMinor: Long,
    val rolloverEnabled: Boolean = false,
    val alertThresholdPct: Int = 80
)

@Entity(
    tableName = "bills",
    indices = [Index("ledgerId"), Index("walletId"), Index("categoryId")]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val name: String,
    val amountMinor: Long,
    val isVariableAmount: Boolean = false,
    val dueDayOfMonth: Int = 1,
    val frequency: String = BillFrequency.MONTHLY.name,
    val walletId: Long,
    val categoryId: Long,
    val remindDaysBefore: Int = 3,
    val autoPost: Boolean = false,
    val lastPaidCycleKey: String? = null,
    val isActive: Boolean = true
)

@Entity(
    tableName = "savings_goals",
    indices = [Index("ledgerId"), Index("linkedWalletId")]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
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

@Entity(
    tableName = "goal_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("goalId"), Index("transactionId"), Index("epochDay")]
)
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val goalId: Long,
    val transactionId: Long? = null,
    val amountMinor: Long,
    val epochDay: Long,
    val note: String = ""
)

@Entity(
    tableName = "recurring_rules",
    indices = [Index("ledgerId"), Index("nextRunEpochDay"), Index("isActive")]
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val title: String,
    val type: String = TransactionType.EXPENSE.name,
    val amountMinor: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val frequency: String = RecurringFrequency.MONTHLY.name,
    val nextRunEpochDay: Long,
    val endEpochDay: Long? = null,
    val autoPost: Boolean = true,
    val isActive: Boolean = true
)

@Entity(
    tableName = "net_worth_snapshots",
    primaryKeys = ["epochDay", "ledgerId"],
    indices = [Index("ledgerId")]
)
data class NetWorthSnapshotEntity(
    val epochDay: Long,
    @ColumnInfo(defaultValue = "'personal'")
    val ledgerId: String = DEFAULT_LEDGER_ID,
    val assetsMinor: Long,
    val liabilitiesMinor: Long,
    val netWorthMinor: Long
)
