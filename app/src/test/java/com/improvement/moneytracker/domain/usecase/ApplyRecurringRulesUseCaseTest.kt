package com.improvement.moneytracker.domain.usecase

import androidx.room.withTransaction
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.RecurringRuleDao
import com.improvement.moneytracker.data.local.RecurringRuleEntity
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.TransactionEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class ApplyRecurringRulesUseCaseTest {

    private lateinit var db: MoneyDatabase
    private lateinit var ruleDao: RecurringRuleDao
    private lateinit var txDao: TransactionDao
    private lateinit var useCase: ApplyRecurringRulesUseCase

    @Before
    fun setUp() {
        db = mockk(relaxed = true)
        ruleDao = mockk(relaxed = true)
        txDao = mockk(relaxed = true)
        every { db.recurringRuleDao() } returns ruleDao
        every { db.transactionDao() } returns txDao

        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { db.withTransaction(any<suspend () -> Any?>()) } coAnswers {
            val block = secondArg<suspend () -> Any?>()
            block.invoke()
        }
        useCase = ApplyRecurringRulesUseCase(db)
    }

    @After
    fun tearDown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    @Test
    fun `applies autoPost and pending approval rules and advances nextRunEpochDay`() = runTest {
        val dec15 = LocalDate.of(2026, 12, 15).toEpochDay()
        val dec30 = LocalDate.of(2026, 12, 30).toEpochDay()
        val jan1 = LocalDate.of(2027, 1, 1).toEpochDay()

        val payrollRule = RecurringRuleEntity(
            id = 1L,
            title = "15th/30th Payroll",
            type = TransactionType.INCOME.name,
            amountMinor = 2_800_000L,
            walletId = 4L,
            categoryId = 10L,
            frequency = RecurringFrequency.SEMI_MONTHLY.name,
            nextRunEpochDay = dec15,
            autoPost = true,
            isActive = true
        )
        val meralcoRule = RecurringRuleEntity(
            id = 2L,
            title = "Meralco Bill",
            type = TransactionType.EXPENSE.name,
            amountMinor = 245_000L,
            walletId = 2L,
            categoryId = 4L,
            frequency = RecurringFrequency.MONTHLY.name,
            nextRunEpochDay = dec15,
            endEpochDay = dec15,
            autoPost = false,
            isActive = true
        )

        coEvery { ruleDao.getActiveRulesDueOnOrBefore(dec15) } returns listOf(payrollRule, meralcoRule)
        coEvery { txDao.upsertTransactionWithDetails(any(), any(), any()) } returns 101L
        coEvery { ruleDao.upsertRule(any()) } returns 1L

        val generated = useCase(todayEpochDay = dec15)

        assertEquals(2, generated)
        coVerify(exactly = 1) {
            txDao.upsertTransactionWithDetails(
                match<TransactionEntity> { it.recurringRuleId == 1L && !it.isPending && it.epochDay == dec15 },
                emptyList(),
                emptyList()
            )
        }
        coVerify(exactly = 1) {
            txDao.upsertTransactionWithDetails(
                match<TransactionEntity> { it.recurringRuleId == 2L && it.isPending && it.epochDay == dec15 },
                emptyList(),
                emptyList()
            )
        }
        coVerify(exactly = 1) {
            ruleDao.upsertRule(match { it.id == 1L && it.nextRunEpochDay == dec30 && it.isActive })
        }
        coVerify(exactly = 1) {
            ruleDao.upsertRule(match { it.id == 2L && it.nextRunEpochDay > dec15 && !it.isActive && it.nextRunEpochDay < jan1 + 31 })
        }
    }
}
