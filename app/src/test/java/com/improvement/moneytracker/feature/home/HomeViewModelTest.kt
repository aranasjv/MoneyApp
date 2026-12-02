package com.improvement.moneytracker.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.home.ui.HomeEffect
import com.improvement.moneytracker.feature.home.ui.HomeUiEvent
import com.improvement.moneytracker.feature.home.ui.HomeUiState
import com.improvement.moneytracker.feature.home.ui.HomeViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore

    private lateinit var insightsRepository: InsightsRepository
    private lateinit var walletRepository: WalletRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var budgetBillRepository: BudgetBillRepository
    private lateinit var settingsRepository: SettingsRepository

    private lateinit var settingsFlow: MutableStateFlow<MoneySettingsSnapshot>
    private lateinit var billsFlow: MutableStateFlow<List<BillWithComputedStatus>>
    private lateinit var transactionsFlow: MutableStateFlow<List<TransactionModel>>

    private val today = CalendarUtils.todayEpochDay()

    private val sampleSafeToSpend = SafeToSpendSummary(
        dailyAllowanceMinor = 100_000L,
        todaySpendMinor = 25_000L,
        remainingTodayMinor = 75_000L,
        overPaceMinor = 0L,
        todaySpendRatio = 0.25f,
        cycleBudgetRemainingMinor = 1_200_000L,
        unpaidBillsDueInCycleMinor = 245_000L,
        remainingDaysInCycle = 12,
        status = DailySpendStatus.ON_TRACK,
        isLiquidCashFallback = false,
        onBudgetStreakDays = 4
    )

    private val sampleCashflow = MonthlyCashflowSummary(
        cycleKey = "2026-12",
        incomeMinor = 2_800_000L,
        expenseMinor = 500_000L,
        refundOffsetMinor = 0L,
        netCashflowMinor = 2_300_000L,
        transferVolumeMinor = 0L,
        savingsRatePct = 82
    )

    private val sampleCoach = FinanceCoachInsight(
        headline = "4-day on-budget streak!",
        summary = "On track today.",
        highlights = emptyList(),
        suggestions = emptyList(),
        source = AnalysisSource.LOCAL
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
        insightsRepository = mockk(relaxed = true)
        walletRepository = mockk(relaxed = true)
        transactionRepository = mockk(relaxed = true)
        budgetBillRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        settingsFlow = MutableStateFlow(MoneySettingsSnapshot(themeMode = ThemeMode.LIGHT))
        billsFlow = MutableStateFlow(emptyList())
        transactionsFlow = MutableStateFlow(emptyList())

        every { insightsRepository.observeSafeToSpendSummary() } returns flowOf(sampleSafeToSpend)
        every { insightsRepository.observeMonthlyCashflow(any()) } returns flowOf(sampleCashflow)
        every { insightsRepository.observeLocalCoachInsight() } returns flowOf(sampleCoach)
        every { budgetBillRepository.observeBillsWithStatus() } returns billsFlow
        every { settingsRepository.settingsFlow } returns settingsFlow
        every { walletRepository.observeWalletsWithBalance() } returns flowOf(
            listOf(
                WalletWithBalance(
                    wallet = WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET),
                    currentBalanceMinor = 540_000L
                )
            )
        )
        every { transactionRepository.observeTransactions() } returns transactionsFlow
        every { transactionRepository.observeAllCategories() } returns flowOf(
            listOf(
                CategoryModel(id = 10L, name = "Food & Dining", type = CategoryType.EXPENSE)
            )
        )
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    private fun createViewModel(): HomeViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(
                    insightsRepository = insightsRepository,
                    walletRepository = walletRepository,
                    transactionRepository = transactionRepository,
                    budgetBillRepository = budgetBillRepository,
                    settingsRepository = settingsRepository
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[HomeViewModel::class.java]
    }

    private suspend fun ReceiveTurbine<HomeUiState>.awaitSuccess(): HomeUiState.Success {
        while (true) {
            val item = awaitItem()
            if (item is HomeUiState.Success) return item
        }
    }

    @Test
    fun uiState_capsRecentTransactionsAtFive_andPrioritizesOverdueBill() = runTest(testDispatcher) {
        val txs = (1L..7L).map { id ->
            TransactionModel(
                id = id,
                type = TransactionType.EXPENSE,
                amountMinor = id * 10_000L,
                walletId = 1L,
                categoryId = 10L,
                epochDay = today,
                timestampMillis = id * 1_000L,
                merchant = "Merchant $id"
            )
        }
        transactionsFlow.value = txs

        billsFlow.value = listOf(
            BillWithComputedStatus(
                bill = BillModel(id = 1L, name = "Paid Fiber", amountMinor = 150_000L, walletId = 1L, categoryId = 10L),
                status = BillStatus.PAID,
                dueEpochDay = today - 2L,
                daysUntilDue = -2L
            ),
            BillWithComputedStatus(
                bill = BillModel(id = 2L, name = "Due Soon Water", amountMinor = 42_000L, walletId = 1L, categoryId = 10L),
                status = BillStatus.DUE_SOON,
                dueEpochDay = today + 1L,
                daysUntilDue = 1L
            ),
            BillWithComputedStatus(
                bill = BillModel(id = 3L, name = "Overdue Electric", amountMinor = 245_000L, walletId = 1L, categoryId = 10L),
                status = BillStatus.OVERDUE,
                dueEpochDay = today - 1L,
                daysUntilDue = -1L
            )
        )

        val vm = createViewModel()
        vm.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            val state = awaitSuccess()
            assertEquals(5, state.data.recentTransactions.size)
            assertEquals(7L, state.data.recentTransactions.first().transaction.id)
            assertNotNull(state.data.priorityBill)
            assertEquals("Overdue Electric", state.data.priorityBill?.bill?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cycleTheme_andToggleBalanceMask_delegateToSettingsRepository() = runTest(testDispatcher) {
        coEvery { settingsRepository.toggleHideAmountsPrivacyMode() } returns true
        val vm = createViewModel()
        vm.uiState.test {
            awaitSuccess()

            vm.onEvent(HomeUiEvent.ToggleBalanceMask)
            advanceUntilIdle()
            coVerify(exactly = 1) { settingsRepository.toggleHideAmountsPrivacyMode() }

            vm.onEvent(HomeUiEvent.CycleTheme)
            advanceUntilIdle()
            coVerify(exactly = 1) { settingsRepository.setThemeMode(ThemeMode.DARK) }

            settingsFlow.value = MoneySettingsSnapshot(themeMode = ThemeMode.DARK)
            awaitSuccess()
            vm.onEvent(HomeUiEvent.CycleTheme)
            advanceUntilIdle()
            coVerify(exactly = 1) { settingsRepository.setThemeMode(ThemeMode.PINK) }

            settingsFlow.value = MoneySettingsSnapshot(themeMode = ThemeMode.PINK)
            awaitSuccess()
            vm.onEvent(HomeUiEvent.CycleTheme)
            advanceUntilIdle()
            coVerify(exactly = 1) { settingsRepository.setThemeMode(ThemeMode.LIGHT) }

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun payBill_callsBudgetBillRepository_andEmitsMessage() = runTest(testDispatcher) {
        billsFlow.value = listOf(
            BillWithComputedStatus(
                bill = BillModel(id = 42L, name = "Meralco", amountMinor = 245_000L, walletId = 1L, categoryId = 10L),
                status = BillStatus.DUE_SOON,
                dueEpochDay = today + 1L,
                daysUntilDue = 1L
            )
        )
        coEvery { budgetBillRepository.markBillPaid(billId = 42L) } returns 99L

        val vm = createViewModel()
        vm.uiState.test {
            awaitSuccess()
            vm.effects.test {
                vm.onEvent(HomeUiEvent.PayBill(42L))
                advanceUntilIdle()
                coVerify(exactly = 1) { budgetBillRepository.markBillPaid(billId = 42L) }
                val effect = awaitItem()
                assertTrue(effect is HomeEffect.ShowMessage)
                assertEquals(99L, (effect as HomeEffect.ShowMessage).undoTransactionId)
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deleteAndUndoTransaction_deletesAndRestoresViaRepository() = runTest(testDispatcher) {
        val tx = TransactionModel(
            id = 55L,
            type = TransactionType.EXPENSE,
            amountMinor = 22_000L,
            walletId = 1L,
            categoryId = 10L,
            epochDay = today,
            timestampMillis = 1_000L,
            merchant = "Jollibee"
        )
        transactionsFlow.value = listOf(tx)
        coEvery { transactionRepository.upsertTransaction(tx) } returns 55L

        val vm = createViewModel()
        vm.uiState.test {
            awaitSuccess()
            vm.effects.test {
                vm.onEvent(HomeUiEvent.DeleteTransaction(tx))
                advanceUntilIdle()
                coVerify(exactly = 1) { transactionRepository.deleteTransaction(55L) }
                val deletedEffect = awaitItem() as HomeEffect.ShowMessage
                assertEquals(55L, deletedEffect.undoTransactionId)

                vm.undoDelete(55L)
                advanceUntilIdle()
                coVerify(exactly = 1) { transactionRepository.upsertTransaction(tx) }
                val restoredEffect = awaitItem() as HomeEffect.ShowMessage
                assertEquals("Restored transaction", restoredEffect.message)
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
