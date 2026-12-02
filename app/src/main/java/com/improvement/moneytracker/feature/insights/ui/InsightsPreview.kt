package com.improvement.moneytracker.feature.insights.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.improvement.moneytracker.core.designsystem.CashflowBarPoint
import com.improvement.moneytracker.core.designsystem.NetWorthChartPoint
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.InsightsRange
import com.improvement.moneytracker.core.model.InsightsSegment
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.DailyCalendarSpend
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.FinanceSuggestionItem
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import java.time.YearMonth

private fun sampleInsightsSuccessState(segment: InsightsSegment): InsightsUiState.Success {
    val today = CalendarUtils.todayEpochDay()
    val month = YearMonth.now()
    val foodCat = CategoryModel(id = 1L, name = "Food & Dining", colorHex = "#006C51")
    val transCat = CategoryModel(id = 2L, name = "Transport & Commute", colorHex = "#007DFE")
    val coffeeCat = CategoryModel(id = 3L, name = "Coffee & Merienda", colorHex = "#D97706")

    return InsightsUiState.Success(
        selectedSegment = segment,
        selectedRange = InsightsRange.THIS_MONTH,
        currencyCode = "PHP",
        hideAmounts = false,
        coachInsight = FinanceCoachInsight(
            headline = "Healthy 38% savings pace this cycle",
            summary = "You have ₱950/day safe to spend across 14 remaining day(s) in this cycle. Food & Dining leads spending at 52% of outflows.",
            highlights = listOf("Savings rate: 38%", "Spending vs last cycle: -11%", "Liquid cash: ₱26,400"),
            suggestions = listOf(
                FinanceSuggestionItem(
                    title = "Food & Dining",
                    actionBadge = "82% used",
                    detail = "₱2,200 remaining before hitting your Food & Dining cap."
                )
            ),
            source = AnalysisSource.LOCAL
        ),
        spending = SpendingSectionState(
            categoryBreakdown = listOf(
                CategorySpendSummary(foodCat, 1L, "Food & Dining", "#006C51", 980_000L, 0.52f, 12),
                CategorySpendSummary(transCat, 2L, "Transport & Commute", "#007DFE", 540_000L, 0.29f, 8),
                CategorySpendSummary(coffeeCat, 3L, "Coffee & Merienda", "#D97706", 360_000L, 0.19f, 9)
            ),
            totalSpentMinor = 1_880_000L,
            momComparison = MonthOverMonthComparison(
                currentExpenseMinor = 1_880_000L,
                previousExpenseMinor = 2_120_000L,
                deltaMinor = -240_000L,
                deltaPct = -11.3,
                savingsRatePct = 38
            ),
            currentCashflow = MonthlyCashflowSummary(
                cycleKey = "2026-12",
                incomeMinor = 3_050_000L,
                expenseMinor = 1_880_000L,
                refundOffsetMinor = 0L,
                netCashflowMinor = 1_170_000L,
                transferVolumeMinor = 0L,
                savingsRatePct = 38
            )
        ),
        calendar = CalendarSectionState(
            selectedMonth = month,
            selectedDateEpochDay = today,
            todayEpochDay = today,
            dailySpends = mapOf(
                today to DailyCalendarSpend(today, 45_000L, 0L, 2, DailySpendStatus.ON_TRACK),
                today - 1 to DailyCalendarSpend(today - 1, 92_000L, 0L, 3, DailySpendStatus.NEAR_LIMIT),
                today - 2 to DailyCalendarSpend(today - 2, 145_000L, 0L, 4, DailySpendStatus.OVER_PACE)
            ),
            selectedDaySpend = DailyCalendarSpend(today, 45_000L, 0L, 2, DailySpendStatus.ON_TRACK)
        ),
        trends = TrendsSectionState(
            cashflowPoints = listOf(
                CashflowBarPoint("Sep", 4_500_000L, 2_600_000L),
                CashflowBarPoint("Oct", 4_500_000L, 2_850_000L),
                CashflowBarPoint("Nov", 4_500_000L, 2_120_000L),
                CashflowBarPoint("Dec", 3_050_000L, 1_880_000L)
            ),
            netWorthPoints = listOf(
                NetWorthChartPoint("Sep", 3_100_000L),
                NetWorthChartPoint("Oct", 3_550_000L),
                NetWorthChartPoint("Nov", 4_120_000L),
                NetWorthChartPoint("Dec", 4_720_000L)
            ),
            monthlyBudgetCapMinor = 3_000_000L
        )
    )
}

@Preview(name = "Insights Loading", showBackground = true)
@Composable
private fun InsightsLoadingPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            InsightsScreen(uiState = InsightsUiState.Loading, onEvent = {})
        }
    }
}

@Preview(name = "Insights Spending Light", showBackground = true)
@Composable
private fun InsightsSpendingLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            InsightsScreen(uiState = sampleInsightsSuccessState(InsightsSegment.SPENDING), onEvent = {})
        }
    }
}

@Preview(name = "Insights Calendar Dark", showBackground = true)
@Composable
private fun InsightsCalendarDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            InsightsScreen(uiState = sampleInsightsSuccessState(InsightsSegment.CALENDAR), onEvent = {})
        }
    }
}

@Preview(name = "Insights Trends Pink", showBackground = true)
@Composable
private fun InsightsTrendsPinkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.PINK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            InsightsScreen(uiState = sampleInsightsSuccessState(InsightsSegment.TRENDS), onEvent = {})
        }
    }
}
