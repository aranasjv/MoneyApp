package com.improvement.moneytracker.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.GoalRepository
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.AutoBudgetAllocationItem
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import com.improvement.moneytracker.domain.SavingsGoalProgress
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.plan.ui.PlanEffect
import com.improvement.moneytracker.feature.plan.ui.PlanUiEvent
import com.improvement.moneytracker.feature.plan.ui.PlanUiState
import com.improvement.moneytracker.feature.plan.ui.PlanViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore
    private var activeVm: PlanViewModel? = null

    private lateinit var walletRepository: WalletRepository
    private lateinit var budgetBillRepository: BudgetBillRepository
    private lateinit var goalRepository: GoalRepository
    private lateinit var insightsRepository: InsightsRepository
    private lateinit var transactionRepository: TransactionRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
        walletRepository = mockk(relaxed = true)
        budgetBillRepository = mockk(relaxed = true)
        goalRepository = mockk(relaxed = true)
        insightsRepository = mockk(relaxed = true)
        transactionRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        val scopeJob = activeVm?.viewModelScope?.coroutineContext?.get(Job)
        activeVm = null
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        val deadline = System.currentTimeMillis() + 500L
        while (scopeJob != null && !scopeJob.isCompleted && System.currentTimeMillis() < deadline) {
            Thread.sleep(5)
            testDispatcher.scheduler.advanceUntilIdle()
        }
        Dispatchers.resetMain()
    }

    private fun stubHappyPath(
        wallets: List<WalletWithBalance> = sampleWallets(),
        budgets: List<CategoryBudgetProgress> = sampleBudgets(),
        bills: List<BillWithComputedStatus> = sampleBills(),
        goals: List<SavingsGoalProgress> = sampleGoals()
    ) {
        every { walletRepository.observeWalletsWithBalance() } returns flowOf(wallets)
        every { insightsRepository.observeNetWorthSummary() } returns flowOf(
            NetWorthSummary(
                assetsMinor = 6_000_000L,
                liabilitiesMinor = 1_200_000L,
                netWorthMinor = 4_800_000L,
                liquidCashMinor = 2_500_000L
            )
        )
        every { insightsRepository.observeSafeToSpendSummary() } returns flowOf(
            SafeToSpendSummary(
                dailyAllowanceMinor = 90_000L,
                todaySpendMinor = 15_000L,
                remainingTodayMinor = 75_000L,
                overPaceMinor = 0L,
                todaySpendRatio = 0.17f,
                cycleBudgetRemainingMinor = 1_400_000L,
                unpaidBillsDueInCycleMinor = 169_900L,
                remainingDaysInCycle = 15,
                status = DailySpendStatus.ON_TRACK,
                isLiquidCashFallback = false,
                onBudgetStreakDays = 4
            )
        )
        every { insightsRepository.observeMonthlyCashflow(any()) } returns flowOf(
            MonthlyCashflowSummary(
                cycleKey = "2026-12",
                incomeMinor = 4_500_000L,
                expenseMinor = 1_600_000L,
                refundOffsetMinor = 0L,
                netCashflowMinor = 2_900_000L,
                transferVolumeMinor = 0L,
                savingsRatePct = 64
            )
        )
        every { budgetBillRepository.observeBudgetsForCurrentCycle() } returns flowOf(budgets.map { it.budget })
        every { budgetBillRepository.observeBudgetProgressForCurrentCycle() } returns flowOf(budgets)
        every { budgetBillRepository.observeBillsWithStatus() } returns flowOf(bills)
        every { goalRepository.observeGoalsProgress() } returns flowOf(goals)
        every { transactionRepository.observeCategories() } returns flowOf(
            listOf(
                CategoryModel(id = 10L, name = "Groceries", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.NEEDS),
                CategoryModel(id = 11L, name = "Coffee", type = CategoryType.EXPENSE, budgetGroup = BudgetGroup.WANTS)
            )
        )
        every { settingsRepository.settingsFlow } returns flowOf(MoneySettingsSnapshot())
    }

    private fun createViewModel(): PlanViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PlanViewModel(
                    walletRepository = walletRepository,
                    budgetBillRepository = budgetBillRepository,
                    goalRepository = goalRepository,
                    insightsRepository = insightsRepository,
                    transactionRepository = transactionRepository,
                    settingsRepository = settingsRepository
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[PlanViewModel::class.java].also {
            activeVm = it
        }
    }

    @Test
    fun `uiState transitions from Loading to Success and groups wallets accurately`() = runTest(testDispatcher) {
        stubHappyPath()
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(PlanUiState.Loading, awaitItem())
            val state = awaitItem() as PlanUiState.Success

            assertEquals(PlanSegment.WALLETS, state.selectedSegment)
            assertEquals(4_800_000L, state.netWorth.netWorthMinor)
            assertEquals(1, state.cashEWalletGroup.size)
            assertEquals(2, state.bankVaultGroup.size)
            assertEquals(1, state.creditCardGroup.size)
            assertEquals(3_000_000L, state.totalMonthlyBudgetLimitMinor)
            assertEquals(1_600_000L, state.totalMonthlySpentMinor)
            assertEquals(1, state.categoryBudgets.size)
            assertEquals(6_400_000L, state.totalEarmarkedSavingsMinor)

            vm.onEvent(PlanUiEvent.SelectSegment(PlanSegment.BUDGETS))
            val budgetState = awaitItem() as PlanUiState.Success
            assertEquals(PlanSegment.BUDGETS, budgetState.selectedSegment)

            vm.onEvent(PlanUiEvent.SelectSegment(PlanSegment.GOALS))
            val goalsState = awaitItem() as PlanUiState.Success
            assertEquals(PlanSegment.GOALS, goalsState.selectedSegment)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `wallet save reconcile and delete delegate to WalletRepository`() = runTest(testDispatcher) {
        stubHappyPath()
        coEvery { walletRepository.upsertWallet(any()) } returns 10L
        coEvery { walletRepository.reconcileWalletBalance(1L, 300_000L, "Counted cash") } returns 55L
        val vm = createViewModel()

        val newWallet = WalletModel(name = "Maya", type = WalletType.E_WALLET, initialBalanceMinor = 200_000L)
        vm.effects.test {
            vm.onEvent(PlanUiEvent.SaveWallet(newWallet))
            advanceUntilIdle()
            coVerify { walletRepository.upsertWallet(newWallet) }
            assertEquals(PlanEffect.ShowSnackbar("Wallet Maya added"), awaitItem())

            vm.onEvent(PlanUiEvent.ReconcileWallet(1L, 300_000L, "Counted cash"))
            advanceUntilIdle()
            coVerify { walletRepository.reconcileWalletBalance(1L, 300_000L, "Counted cash") }
            assertEquals(PlanEffect.ShowSnackbar("Balance reconciled"), awaitItem())

            vm.onEvent(PlanUiEvent.DeleteWallet(1L))
            advanceUntilIdle()
            coVerify { walletRepository.deleteWallet(1L) }
            assertEquals(PlanEffect.ShowSnackbar("Wallet deleted"), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `apply auto budget and mark bill paid delegate to BudgetBillRepository`() = runTest(testDispatcher) {
        stubHappyPath()
        coEvery { budgetBillRepository.markBillPaid(7L) } returns 99L
        val vm = createViewModel()
        val allocations = listOf(
            AutoBudgetAllocationItem(10L, "Groceries", BudgetGroup.NEEDS, 2_250_000L, 50)
        )

        vm.effects.test {
            vm.onEvent(PlanUiEvent.ApplyAutoBudget(4_500_000L, allocations, rolloverEnabled = true))
            advanceUntilIdle()
            coVerify { budgetBillRepository.applyAutoBudgetAllocation(4_500_000L, allocations) }
            coVerify { budgetBillRepository.upsertBudget(match { it.rolloverEnabled }) }
            assertEquals(PlanEffect.ShowSnackbar("50/30/20 budget applied"), awaitItem())

            vm.onEvent(PlanUiEvent.MarkBillPaid(7L))
            advanceUntilIdle()
            coVerify { budgetBillRepository.markBillPaid(7L) }
            assertEquals(PlanEffect.ShowSnackbar("Bill marked as paid"), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rollover effectiveLimitMinor and rolloverDeltaMinor surface in PlanUiState`() = runTest(testDispatcher) {
        val budgetsWithRollover = listOf(
            CategoryBudgetProgress(
                budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 3_000_000L, rolloverEnabled = true),
                category = null,
                title = "Overall Monthly Budget",
                spentMinor = 1_600_000L,
                remainingMinor = 1_900_000L,
                progressRatio = 0.46f,
                isNearLimit = false,
                isOverBudget = false,
                effectiveLimitMinor = 3_500_000L,
                rolloverDeltaMinor = 500_000L
            )
        )
        stubHappyPath(budgets = budgetsWithRollover)
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(PlanUiState.Loading, awaitItem())
            val state = awaitItem() as PlanUiState.Success
            assertEquals(3_500_000L, state.totalMonthlyBudgetLimitMinor)
            assertEquals(500_000L, state.overallBudget?.rolloverDeltaMinor)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `goal save and contribute delegate to GoalRepository and pay card emits navigation effect`() = runTest(testDispatcher) {
        stubHappyPath()
        coEvery { goalRepository.upsertGoal(any()) } returns 5L
        coEvery { goalRepository.addContribution(1L, 100_000L, 2L, "Bonus") } returns 8L
        val vm = createViewModel()
        val goal = SavingsGoalModel(name = "Japan Trip", targetAmountMinor = 8_000_000L)

        vm.effects.test {
            vm.onEvent(PlanUiEvent.SaveGoal(goal))
            advanceUntilIdle()
            coVerify { goalRepository.upsertGoal(goal) }
            assertEquals(PlanEffect.ShowSnackbar("Goal Japan Trip saved"), awaitItem())

            vm.onEvent(PlanUiEvent.ContributeToGoal(1L, 100_000L, 2L, "Bonus"))
            advanceUntilIdle()
            coVerify { goalRepository.addContribution(1L, 100_000L, 2L, "Bonus") }
            assertEquals(PlanEffect.ShowSnackbar("Contribution added"), awaitItem())

            vm.onEvent(PlanUiEvent.PayCreditCard(4L, 1_200_000L))
            assertEquals(PlanEffect.NavigateToPayCard(4L, 1_200_000L), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `upstream error transitions to Error state and Retry recovers`() = runTest(testDispatcher) {
        stubHappyPath()
        val failOnce = MutableStateFlow(true)
        every { walletRepository.observeWalletsWithBalance() } returns flow {
            if (failOnce.value) {
                throw IllegalStateException("DB read error")
            }
            emit(sampleWallets())
        }

        val vm = createViewModel()
        vm.uiState.test {
            assertEquals(PlanUiState.Loading, awaitItem())
            val err = awaitItem() as PlanUiState.Error
            assertEquals("DB read error", err.message)

            failOnce.value = false
            vm.onEvent(PlanUiEvent.Retry)
            val recovered = awaitItem()
            assertTrue(recovered is PlanUiState.Success)

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sampleWallets(): List<WalletWithBalance> = listOf(
        WalletWithBalance(
            wallet = WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET, sortOrder = 0),
            currentBalanceMinor = 500_000L
        ),
        WalletWithBalance(
            wallet = WalletModel(id = 2L, name = "BPI", type = WalletType.BANK, sortOrder = 1),
            currentBalanceMinor = 2_000_000L
        ),
        WalletWithBalance(
            wallet = WalletModel(id = 3L, name = "SeaBank Vault", type = WalletType.SAVINGS_VAULT, sortOrder = 2),
            currentBalanceMinor = 3_500_000L
        ),
        WalletWithBalance(
            wallet = WalletModel(
                id = 4L,
                name = "BPI CC",
                type = WalletType.CREDIT_CARD,
                creditLimitMinor = 5_000_000L,
                dueDay = 25,
                sortOrder = 3
            ),
            currentBalanceMinor = -1_200_000L
        )
    )

    private fun sampleBudgets(): List<CategoryBudgetProgress> = listOf(
        CategoryBudgetProgress(
            budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 3_000_000L),
            category = null,
            title = "Overall Monthly Budget",
            spentMinor = 1_600_000L,
            remainingMinor = 1_400_000L,
            progressRatio = 0.53f,
            isNearLimit = false,
            isOverBudget = false
        ),
        CategoryBudgetProgress(
            budget = BudgetModel(id = 2L, categoryId = 10L, cycleKey = "2026-12", limitMinor = 1_500_000L),
            category = CategoryModel(id = 10L, name = "Groceries"),
            title = "Groceries",
            spentMinor = 900_000L,
            remainingMinor = 600_000L,
            progressRatio = 0.6f,
            isNearLimit = false,
            isOverBudget = false
        )
    )

    private fun sampleBills(): List<BillWithComputedStatus> {
        val today = CalendarUtils.todayEpochDay()
        return listOf(
            BillWithComputedStatus(
                bill = BillModel(id = 7L, name = "PLDT Fiber", amountMinor = 169_900L, dueDayOfMonth = 15, walletId = 1L, categoryId = 10L),
                status = BillStatus.DUE_SOON,
                dueEpochDay = today + 2,
                daysUntilDue = 2
            )
        )
    }

    private fun sampleGoals(): List<SavingsGoalProgress> = listOf(
        SavingsGoalProgress(
            goal = SavingsGoalModel(id = 1L, name = "Emergency Fund", targetAmountMinor = 10_000_000L, savedAmountMinor = 6_400_000L),
            remainingMinor = 3_600_000L,
            progressRatio = 0.64f,
            monthlyPaceNeededMinor = 600_000L
        )
    )
}
