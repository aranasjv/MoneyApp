package com.improvement.moneytracker.domain.usecase

import androidx.room.withTransaction
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.TransactionEntity
import com.improvement.moneytracker.domain.CalendarUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Evaluates all active [com.improvement.moneytracker.data.local.RecurringRuleEntity] rows whose
 * `nextRunEpochDay <= todayEpochDay`, creating posted or pending transactions and advancing `nextRunEpochDay`.
 */
@Singleton
class ApplyRecurringRulesUseCase @Inject constructor(
    private val db: MoneyDatabase
) {
    suspend operator fun invoke(todayEpochDay: Long = CalendarUtils.todayEpochDay()): Int =
        withContext(Dispatchers.IO) {
            var generatedCount = 0
            db.withTransaction {
                val ruleDao = db.recurringRuleDao()
                val txDao = db.transactionDao()
                val dueRules = ruleDao.getActiveRulesDueOnOrBefore(todayEpochDay)
                val nowMillis = System.currentTimeMillis()

                for (rule in dueRules) {
                    val freq = runCatching { RecurringFrequency.valueOf(rule.frequency) }
                        .getOrDefault(RecurringFrequency.MONTHLY)
                    var cursorDay = rule.nextRunEpochDay
                    var guard = 0

                    while (cursorDay <= todayEpochDay &&
                        (rule.endEpochDay == null || cursorDay <= rule.endEpochDay) &&
                        guard < MAX_CATCHUP_OCCURRENCES
                    ) {
                        txDao.upsertTransactionWithDetails(
                            entity = TransactionEntity(
                                ledgerId = rule.ledgerId,
                                type = rule.type,
                                amountMinor = rule.amountMinor,
                                walletId = rule.walletId,
                                toWalletId = rule.toWalletId,
                                categoryId = rule.categoryId,
                                epochDay = cursorDay,
                                timestampMillis = nowMillis,
                                merchant = rule.title,
                                notes = if (rule.autoPost) "Recurring rule" else "Recurring — awaiting approval",
                                analysisSource = AnalysisSource.MANUAL.name,
                                recurringRuleId = rule.id,
                                isPending = !rule.autoPost
                            ),
                            splits = emptyList(),
                            tagIds = emptyList()
                        )
                        generatedCount++
                        cursorDay = CalendarUtils.nextRecurringEpochDay(cursorDay, freq)
                        guard++
                    }

                    val stillActive = rule.endEpochDay == null || cursorDay <= rule.endEpochDay
                    ruleDao.upsertRule(
                        rule.copy(
                            nextRunEpochDay = cursorDay,
                            isActive = stillActive
                        )
                    )
                }
            }
            generatedCount
        }

    companion object {
        private const val MAX_CATCHUP_OCCURRENCES = 24
    }
}
