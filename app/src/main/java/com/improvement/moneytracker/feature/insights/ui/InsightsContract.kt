package com.improvement.moneytracker.feature.insights.ui

import androidx.compose.runtime.Immutable
import com.improvement.moneytracker.core.designsystem.CashflowBarPoint
import com.improvement.moneytracker.core.designsystem.CategoryDonutSlice
import com.improvement.moneytracker.core.designsystem.NetWorthChartPoint
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.InsightsRange
import com.improvement.moneytracker.core.model.InsightsSegment
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.DailyCalendarSpend
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import java.time.YearMonth

@Immutable
data class SpendingSectionState(
    val categoryBreakdown: List<CategorySpendSummary>,
    val totalSpentMinor: Long,
    val momComparison: MonthOverMonthComparison,
    val currentCashflow: MonthlyCashflowSummary
)

@Immutable
data class CalendarSectionState(
    val selectedMonth: YearMonth,
    val selectedDateEpochDay: Long,
    val todayEpochDay: Long,
    val dailySpends: Map<Long, DailyCalendarSpend>,
    val selectedDaySpend: DailyCalendarSpend?
)

@Immutable
data class TrendsSectionState(
    val cashflowPoints: List<CashflowBarPoint>,
    val netWorthPoints: List<NetWorthChartPoint>,
    val monthlyBudgetCapMinor: Long?
)

@Immutable
sealed interface InsightsUiState {
    data object Loading : InsightsUiState

    @Immutable
    data class Error(val message: String) : InsightsUiState

    @Immutable
    data class Success(
        val selectedSegment: InsightsSegment = InsightsSegment.SPENDING,
        val selectedRange: InsightsRange = InsightsRange.THIS_MONTH,
        val currencyCode: String = DEFAULT_CURRENCY_CODE,
        val hideAmounts: Boolean = false,
        val coachInsight: FinanceCoachInsight,
        val isRefreshingCoach: Boolean = false,
        val spending: SpendingSectionState,
        val calendar: CalendarSectionState,
        val trends: TrendsSectionState
    ) : InsightsUiState
}

@Immutable
sealed interface InsightsEffect {
    data class ShowSnackbar(val message: String) : InsightsEffect
    data class NavigateToCategoryLedger(val categoryId: Long) : InsightsEffect
    data class NavigateToDayLedger(val epochDay: Long) : InsightsEffect
    data object OpenAddTransaction : InsightsEffect
    data object OpenSettings : InsightsEffect
}

sealed interface InsightsUiEvent {
    data class SelectSegment(val segment: InsightsSegment) : InsightsUiEvent
    data class SelectRange(val range: InsightsRange) : InsightsUiEvent
    data object PreviousMonth : InsightsUiEvent
    data object NextMonth : InsightsUiEvent
    data object JumpToToday : InsightsUiEvent
    data class SelectCalendarDate(val epochDay: Long) : InsightsUiEvent
    data class CategoryDrillDown(val categoryId: Long) : InsightsUiEvent
    data class OpenDayInLedger(val epochDay: Long) : InsightsUiEvent
    data object RefreshCoach : InsightsUiEvent
    data object AddTransaction : InsightsUiEvent
    data object OpenSettings : InsightsUiEvent
    data object Retry : InsightsUiEvent
}

@Immutable
data class DonutCategoryRenderItem(
    val summary: CategorySpendSummary,
    val slice: CategoryDonutSlice
)
