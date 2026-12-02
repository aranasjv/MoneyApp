package com.improvement.moneytracker.feature.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BudgetModel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.InsightsRange
import com.improvement.moneytracker.core.model.InsightsSegment
import com.improvement.moneytracker.core.model.NetWorthSnapshotModel
import com.improvement.moneytracker.data.repository.BudgetBillRepository
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.DailyCalendarSpend
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.FinanceSuggestionItem
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.MonthlyTrendPoint
import com.improvement.moneytracker.feature.insights.ui.InsightsEffect
import com.improvement.moneytracker.feature.insights.ui.InsightsUiEvent
import com.improvement.moneytracker.feature.insights.ui.InsightsUiState
import com.improvement.moneytracker.feature.insights.ui.InsightsViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore
    private var activeVm: InsightsViewModel? = null

    private lateinit var insightsRepository: InsightsRepository
    private lateinit var budgetBillRepository: BudgetBillRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
        insightsRepository = mockk(relaxed = true)
        budgetBillRepository = mockk(relaxed = true)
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

    private val defaultCoach = FinanceCoachInsight(
        headline = "Healthy 40% savings pace",
        summary = "Spending is down 10% vs last cycle.",
        highlights = listOf("Savings rate: 40%"),
        suggestions = listOf(
            FinanceSuggestionItem("Dining", "On Track", "Keep daily pace below ₱900.")
        ),
        source = AnalysisSource.LOCAL
    )

    private fun stubHappyPath(
        trends: List<MonthlyTrendPoint> = sampleMultiCycleTrends(),
        netWorthHistory: List<NetWorthSnapshotModel> = sampleNetWorthHistory(),
        thisMonthBreakdown: List<CategorySpendSummary> = sampleBreakdown(),
        threeMonthBreakdown: List<CategorySpendSummary> = sampleBreakdown(),
        aiCoach: FinanceCoachInsight = defaultCoach
    ) {
        val today = CalendarUtils.todayEpochDay()
        every { insightsRepository.observeCategoryBreakdown(InsightsRange.THIS_MONTH) } returns flowOf(thisMonthBreakdown)
        every { insightsRepository.observeCategoryBreakdown(InsightsRange.THREE_MONTHS) } returns flowOf(threeMonthBreakdown)
        every { insightsRepository.observeCategoryBreakdown(any()) } returns flowOf(thisMonthBreakdown)
        every { insightsRepository.observeMonthOverMonthComparison() } returns flowOf(
            MonthOverMonthComparison(
                currentExpenseMinor = 1_800_000L,
                previousExpenseMinor = 2_000_000L,
                deltaMinor = -200_000L,
                deltaPct = -10.0,
                savingsRatePct = 40
            )
        )
        every { insightsRepository.observeMonthlyCashflow(any()) } returns flowOf(
            MonthlyCashflowSummary(
                cycleKey = "2026-12",
                incomeMinor = 3_000_000L,
                expenseMinor = 1_800_000L,
                refundOffsetMinor = 0L,
                netCashflowMinor = 1_200_000L,
                transferVolumeMinor = 0L,
                savingsRatePct = 40
            )
        )
        every { insightsRepository.observeDailyCalendarSpends(any()) } returns flowOf(
            mapOf(
                today to DailyCalendarSpend(today, 45_000L, 0L, 2, DailySpendStatus.ON_TRACK)
            )
        )
        every { insightsRepository.observeMonthlyTrends(any()) } returns flowOf(trends)
        every { insightsRepository.observeNetWorthHistory() } returns flowOf(netWorthHistory)
        every { insightsRepository.observeLocalCoachInsight() } returns flowOf(defaultCoach)
        coEvery { insightsRepository.generateAiCoachInsight() } returns aiCoach
        every { budgetBillRepository.observeBudgetProgressForCurrentCycle() } returns flowOf(
            listOf(
                CategoryBudgetProgress(
                    budget = BudgetModel(id = 1L, categoryId = null, cycleKey = "2026-12", limitMinor = 2_500_000L),
                    category = null,
                    title = "Overall Monthly Budget",
                    spentMinor = 1_800_000L,
                    remainingMinor = 700_000L,
                    progressRatio = 0.72f,
                    isNearLimit = false,
                    isOverBudget = false
                )
            )
        )
        every { settingsRepository.settingsFlow } returns flowOf(MoneySettingsSnapshot())
    }

    private fun createViewModel(): InsightsViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return InsightsViewModel(
                    insightsRepository = insightsRepository,
                    budgetBillRepository = budgetBillRepository,
                    settingsRepository = settingsRepository
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[InsightsViewModel::class.java].also {
            activeVm = it
        }
    }

    @Test
    fun `uiState loads Success and switches segments and date ranges`() = runTest(testDispatcher) {
        stubHappyPath()
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(InsightsUiState.Loading, awaitItem())
            val initial = awaitItem() as InsightsUiState.Success
            assertEquals(InsightsSegment.SPENDING, initial.selectedSegment)
            assertEquals(InsightsRange.THIS_MONTH, initial.selectedRange)
            assertEquals(1_800_000L, initial.spending.totalSpentMinor)
            assertEquals(3, initial.trends.cashflowPoints.size)
            assertEquals(3, initial.trends.netWorthPoints.size)

            vm.onEvent(InsightsUiEvent.SelectRange(InsightsRange.THREE_MONTHS))
            val rangeUpdated = awaitItem() as InsightsUiState.Success
            assertEquals(InsightsRange.THREE_MONTHS, rangeUpdated.selectedRange)
            verify { insightsRepository.observeCategoryBreakdown(InsightsRange.THREE_MONTHS) }

            vm.onEvent(InsightsUiEvent.SelectSegment(InsightsSegment.CALENDAR))
            val calendarState = awaitItem() as InsightsUiState.Success
            assertEquals(InsightsSegment.CALENDAR, calendarState.selectedSegment)

            vm.onEvent(InsightsUiEvent.SelectSegment(InsightsSegment.TRENDS))
            val trendsState = awaitItem() as InsightsUiState.Success
            assertEquals(InsightsSegment.TRENDS, trendsState.selectedSegment)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `trends guard produces fewer than 2 points when only one cycle and one snapshot exist`() = runTest(testDispatcher) {
        val today = CalendarUtils.todayEpochDay()
        stubHappyPath(
            trends = listOf(
                MonthlyTrendPoint("2026-10", "Oct", 0L, 0L, 1_000_000L),
                MonthlyTrendPoint("2026-11", "Nov", 0L, 0L, 1_000_000L),
                MonthlyTrendPoint("2026-12", "Dec", 2_000_000L, 500_000L, 1_000_000L)
            ),
            netWorthHistory = listOf(
                NetWorthSnapshotModel(today, "personal", 1_000_000L, 0L, 1_000_000L)
            )
        )
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(InsightsUiState.Loading, awaitItem())
            val state = awaitItem() as InsightsUiState.Success
            assertTrue(state.trends.cashflowPoints.size < 2)
            assertTrue(state.trends.netWorthPoints.size < 2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `refreshCoach invokes generateAiCoachInsight and updates coach source`() = runTest(testDispatcher) {
        val deepSeekInsight = FinanceCoachInsight(
            headline = "DeepSeek AI Recommendation",
            summary = "Trim dining by 10% this week.",
            highlights = listOf("Savings rate: 40%"),
            suggestions = listOf(
                FinanceSuggestionItem("Dining", "Save ₱500", "Cook 2 extra dinners at home.")
            ),
            source = AnalysisSource.DEEPSEEK
        )
        stubHappyPath(aiCoach = deepSeekInsight)
        val vm = createViewModel()
        advanceUntilIdle()

        vm.uiState.test {
            assertEquals(InsightsUiState.Loading, awaitItem())
            val state = awaitItem() as InsightsUiState.Success
            assertEquals(AnalysisSource.DEEPSEEK, state.coachInsight.source)
            assertEquals("DeepSeek AI Recommendation", state.coachInsight.headline)

            vm.onEvent(InsightsUiEvent.RefreshCoach)
            advanceUntilIdle()
            coVerify(atLeast = 2) { insightsRepository.generateAiCoachInsight() }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `calendar navigation updates month and selected date`() = runTest(testDispatcher) {
        stubHappyPath()
        val vm = createViewModel()
        val initialMonth = YearMonth.now()

        vm.uiState.test {
            assertEquals(InsightsUiState.Loading, awaitItem())
            val initial = awaitItem() as InsightsUiState.Success
            assertEquals(initialMonth, initial.calendar.selectedMonth)

            vm.onEvent(InsightsUiEvent.PreviousMonth)
            val prevState = awaitItem() as InsightsUiState.Success
            assertEquals(initialMonth.minusMonths(1), prevState.calendar.selectedMonth)

            val customDate = initialMonth.minusMonths(1).atDay(10).toEpochDay()
            vm.onEvent(InsightsUiEvent.SelectCalendarDate(customDate))
            val pickedState = awaitItem() as InsightsUiState.Success
            assertEquals(customDate, pickedState.calendar.selectedDateEpochDay)

            vm.onEvent(InsightsUiEvent.JumpToToday)
            val todayState = awaitItem() as InsightsUiState.Success
            assertEquals(CalendarUtils.todayEpochDay(), todayState.calendar.selectedDateEpochDay)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `category drilldown open day in ledger and coach refresh emit expected effects`() = runTest(testDispatcher) {
        stubHappyPath()
        val vm = createViewModel()
        val today = CalendarUtils.todayEpochDay()

        vm.effects.test {
            vm.onEvent(InsightsUiEvent.CategoryDrillDown(42L))
            assertEquals(InsightsEffect.NavigateToCategoryLedger(42L), awaitItem())

            vm.onEvent(InsightsUiEvent.OpenDayInLedger(today))
            assertEquals(InsightsEffect.NavigateToDayLedger(today), awaitItem())

            vm.onEvent(InsightsUiEvent.RefreshCoach)
            assertEquals(InsightsEffect.ShowSnackbar("Coach insights refreshed"), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `upstream error emits Error state and Retry recovers`() = runTest(testDispatcher) {
        stubHappyPath()
        val failOnce = MutableStateFlow(true)
        every { insightsRepository.observeMonthOverMonthComparison() } returns flow {
            if (failOnce.value) {
                throw IllegalStateException("Insights failure")
            }
            emit(
                MonthOverMonthComparison(
                    currentExpenseMinor = 1_000_000L,
                    previousExpenseMinor = 900_000L,
                    deltaMinor = 100_000L,
                    deltaPct = 11.1,
                    savingsRatePct = 50
                )
            )
        }

        val vm = createViewModel()
        vm.uiState.test {
            assertEquals(InsightsUiState.Loading, awaitItem())
            val err = awaitItem() as InsightsUiState.Error
            assertEquals("Insights failure", err.message)

            failOnce.value = false
            vm.onEvent(InsightsUiEvent.Retry)
            val recovered = awaitItem()
            assertTrue(recovered is InsightsUiState.Success)

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sampleBreakdown(): List<CategorySpendSummary> = listOf(
        CategorySpendSummary(
            category = CategoryModel(id = 1L, name = "Food & Dining", colorHex = "#006C51"),
            categoryId = 1L,
            categoryName = "Food & Dining",
            colorHex = "#006C51",
            spentMinor = 1_200_000L,
            percentage = 0.67f,
            transactionCount = 10
        ),
        CategorySpendSummary(
            category = CategoryModel(id = 2L, name = "Transport", colorHex = "#007DFE"),
            categoryId = 2L,
            categoryName = "Transport",
            colorHex = "#007DFE",
            spentMinor = 600_000L,
            percentage = 0.33f,
            transactionCount = 5
        )
    )

    private fun sampleMultiCycleTrends(): List<MonthlyTrendPoint> = listOf(
        MonthlyTrendPoint("2026-10", "Oct", 3_000_000L, 2_100_000L, 4_000_000L),
        MonthlyTrendPoint("2026-11", "Nov", 3_000_000L, 2_000_000L, 5_000_000L),
        MonthlyTrendPoint("2026-12", "Dec", 3_000_000L, 1_800_000L, 6_200_000L)
    )

    private fun sampleNetWorthHistory(): List<NetWorthSnapshotModel> {
        val today = CalendarUtils.todayEpochDay()
        return listOf(
            NetWorthSnapshotModel(today - 60, "personal", 4_200_000L, 200_000L, 4_000_000L),
            NetWorthSnapshotModel(today - 30, "personal", 5_100_000L, 100_000L, 5_000_000L),
            NetWorthSnapshotModel(today, "personal", 6_200_000L, 0L, 6_200_000L)
        )
    }
}
