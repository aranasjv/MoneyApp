package com.improvement.moneytracker.feature.insights.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.improvement.moneytracker.core.designsystem.CashflowBarPoint
import com.improvement.moneytracker.core.designsystem.NetWorthChartPoint
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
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
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.MonthlyTrendPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val insightsRepository: InsightsRepository,
    private val budgetBillRepository: BudgetBillRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _selectedSegment = MutableStateFlow(InsightsSegment.SPENDING)
    private val _selectedRange = MutableStateFlow(InsightsRange.THIS_MONTH)
    private val _calendarSelection = MutableStateFlow(
        CalendarSelection(
            month = YearMonth.now(),
            selectedDateEpochDay = CalendarUtils.todayEpochDay()
        )
    )
    private val _aiCoachInsight = MutableStateFlow<FinanceCoachInsight?>(null)
    private val _isRefreshingCoach = MutableStateFlow(false)
    private val _retryTrigger = MutableStateFlow(0)

    private val _effects = MutableSharedFlow<InsightsEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<InsightsEffect> = _effects.asSharedFlow()

    init {
        refreshCoach(showSnackbar = false)
    }

    private val categoryBreakdownFlow = _selectedRange.flatMapLatest { range ->
        insightsRepository.observeCategoryBreakdown(range)
    }

    private val dailyCalendarFlow = _calendarSelection
        .map { it.month }
        .distinctUntilChanged()
        .flatMapLatest { month ->
            insightsRepository.observeDailyCalendarSpends(month)
        }

    private val monthlyTrendsFlow = _selectedRange.flatMapLatest { range ->
        val monthCount = when (range) {
            InsightsRange.THREE_MONTHS -> 3
            InsightsRange.SIX_MONTHS -> 6
            InsightsRange.YTD -> LocalDate.now().monthValue.coerceIn(2, 12)
            else -> 6
        }
        insightsRepository.observeMonthlyTrends(monthCount)
    }

    private val coachFlow = combine(
        insightsRepository.observeLocalCoachInsight(),
        _aiCoachInsight
    ) { localCoach, aiCoach ->
        aiCoach ?: localCoach
    }

    private val spendingDataFlow = combine(
        categoryBreakdownFlow,
        insightsRepository.observeMonthOverMonthComparison(),
        insightsRepository.observeMonthlyCashflow(),
        coachFlow
    ) { breakdown, mom, cashflow, coach ->
        SpendingBundle(
            breakdown = breakdown,
            mom = mom,
            cashflow = cashflow,
            coach = coach
        )
    }

    private val calendarAndTrendsFlow = combine(
        dailyCalendarFlow,
        monthlyTrendsFlow,
        insightsRepository.observeNetWorthHistory(),
        budgetBillRepository.observeBudgetProgressForCurrentCycle(),
        settingsRepository.settingsFlow
    ) { dailySpends, trends, netWorthHistory, budgets, settings ->
        CalendarTrendsBundle(
            dailySpends = dailySpends,
            trends = trends,
            netWorthHistory = netWorthHistory,
            budgets = budgets,
            settings = settings
        )
    }

    private val controlsFlow = combine(
        _selectedSegment,
        _selectedRange,
        _calendarSelection,
        _isRefreshingCoach
    ) { segment, range, calendarSelection, refreshingCoach ->
        ControlsBundle(
            segment = segment,
            range = range,
            month = calendarSelection.month,
            selectedDateEpochDay = calendarSelection.selectedDateEpochDay,
            isRefreshingCoach = refreshingCoach
        )
    }

    val uiState: StateFlow<InsightsUiState> = _retryTrigger
        .flatMapLatest {
            combine(
                spendingDataFlow,
                calendarAndTrendsFlow,
                controlsFlow
            ) { spending, calTrends, controls ->
                buildSuccessState(spending, calTrends, controls) as InsightsUiState
            }
                .flowOn(Dispatchers.Default)
                .catch { throwable ->
                    emit(InsightsUiState.Error(throwable.message ?: "Unable to load insights."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = InsightsUiState.Loading
        )

    fun selectInitialSegment(segment: InsightsSegment) {
        _selectedSegment.value = segment
    }

    fun refreshCoach(showSnackbar: Boolean = true) {
        viewModelScope.launch {
            _isRefreshingCoach.value = true
            try {
                val insight = insightsRepository.generateAiCoachInsight()
                _aiCoachInsight.value = insight
                if (showSnackbar) {
                    _effects.tryEmit(InsightsEffect.ShowSnackbar("Coach insights refreshed"))
                }
            } catch (throwable: Throwable) {
                if (showSnackbar) {
                    _effects.tryEmit(
                        InsightsEffect.ShowSnackbar(
                            throwable.message ?: "Could not refresh coach insights"
                        )
                    )
                }
            } finally {
                _isRefreshingCoach.value = false
            }
        }
    }

    fun onEvent(event: InsightsUiEvent) {
        when (event) {
            is InsightsUiEvent.SelectSegment -> _selectedSegment.value = event.segment
            is InsightsUiEvent.SelectRange -> _selectedRange.value = event.range

            InsightsUiEvent.PreviousMonth -> {
                val prev = _calendarSelection.value.month.minusMonths(1)
                _calendarSelection.value = CalendarSelection(
                    month = prev,
                    selectedDateEpochDay = prev.atDay(1).toEpochDay()
                )
            }

            InsightsUiEvent.NextMonth -> {
                val next = _calendarSelection.value.month.plusMonths(1)
                _calendarSelection.value = CalendarSelection(
                    month = next,
                    selectedDateEpochDay = next.atDay(1).toEpochDay()
                )
            }

            InsightsUiEvent.JumpToToday -> {
                val today = CalendarUtils.todayEpochDay()
                _calendarSelection.value = CalendarSelection(
                    month = YearMonth.from(LocalDate.ofEpochDay(today)),
                    selectedDateEpochDay = today
                )
            }

            is InsightsUiEvent.SelectCalendarDate -> {
                _calendarSelection.value = CalendarSelection(
                    month = YearMonth.from(LocalDate.ofEpochDay(event.epochDay)),
                    selectedDateEpochDay = event.epochDay
                )
            }

            is InsightsUiEvent.CategoryDrillDown -> {
                _effects.tryEmit(InsightsEffect.NavigateToCategoryLedger(event.categoryId))
            }

            is InsightsUiEvent.OpenDayInLedger -> {
                _effects.tryEmit(InsightsEffect.NavigateToDayLedger(event.epochDay))
            }

            InsightsUiEvent.RefreshCoach -> {
                refreshCoach(showSnackbar = true)
            }

            InsightsUiEvent.AddTransaction -> {
                _effects.tryEmit(InsightsEffect.OpenAddTransaction)
            }

            InsightsUiEvent.OpenSettings -> {
                _effects.tryEmit(InsightsEffect.OpenSettings)
            }

            InsightsUiEvent.Retry -> {
                _retryTrigger.value += 1
            }
        }
    }

    private fun buildSuccessState(
        spending: SpendingBundle,
        calTrends: CalendarTrendsBundle,
        controls: ControlsBundle
    ): InsightsUiState.Success {
        val totalSpent = spending.breakdown.sumOf { it.spentMinor }
        val overallCap = calTrends.budgets
            .firstOrNull { it.budget.categoryId == null }
            ?.budget?.limitMinor

        val activeTrendCycles = calTrends.trends.count { it.incomeMinor > 0L || it.expenseMinor > 0L }
        val cashflowPoints = if (activeTrendCycles >= 2) {
            calTrends.trends.map { point ->
                CashflowBarPoint(
                    label = point.label,
                    incomeMinor = point.incomeMinor,
                    expenseMinor = point.expenseMinor
                )
            }
        } else {
            calTrends.trends
                .filter { it.incomeMinor > 0L || it.expenseMinor > 0L }
                .map { point ->
                    CashflowBarPoint(
                        label = point.label,
                        incomeMinor = point.incomeMinor,
                        expenseMinor = point.expenseMinor
                    )
                }
        }

        val snapshotFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        val netWorthPoints = calTrends.netWorthHistory
            .sortedBy { it.epochDay }
            .map { snapshot ->
                NetWorthChartPoint(
                    label = LocalDate.ofEpochDay(snapshot.epochDay).format(snapshotFormatter),
                    netWorthMinor = snapshot.netWorthMinor
                )
            }

        val todayEpochDay = CalendarUtils.todayEpochDay()
        return InsightsUiState.Success(
            selectedSegment = controls.segment,
            selectedRange = controls.range,
            currencyCode = calTrends.settings.currencyCode,
            hideAmounts = calTrends.settings.hideAmountsPrivacyMode,
            coachInsight = spending.coach,
            isRefreshingCoach = controls.isRefreshingCoach,
            spending = SpendingSectionState(
                categoryBreakdown = spending.breakdown,
                totalSpentMinor = totalSpent,
                momComparison = spending.mom,
                currentCashflow = spending.cashflow
            ),
            calendar = CalendarSectionState(
                selectedMonth = controls.month,
                selectedDateEpochDay = controls.selectedDateEpochDay,
                todayEpochDay = todayEpochDay,
                dailySpends = calTrends.dailySpends,
                selectedDaySpend = calTrends.dailySpends[controls.selectedDateEpochDay]
            ),
            trends = TrendsSectionState(
                cashflowPoints = cashflowPoints,
                netWorthPoints = netWorthPoints,
                monthlyBudgetCapMinor = overallCap
            )
        )
    }

    private data class SpendingBundle(
        val breakdown: List<CategorySpendSummary>,
        val mom: MonthOverMonthComparison,
        val cashflow: MonthlyCashflowSummary,
        val coach: FinanceCoachInsight
    )

    private data class CalendarTrendsBundle(
        val dailySpends: Map<Long, DailyCalendarSpend>,
        val trends: List<MonthlyTrendPoint>,
        val netWorthHistory: List<NetWorthSnapshotModel>,
        val budgets: List<CategoryBudgetProgress>,
        val settings: MoneySettingsSnapshot
    )

    private data class CalendarSelection(
        val month: YearMonth,
        val selectedDateEpochDay: Long
    )

    private data class ControlsBundle(
        val segment: InsightsSegment,
        val range: InsightsRange,
        val month: YearMonth,
        val selectedDateEpochDay: Long,
        val isRefreshingCoach: Boolean
    )
}
