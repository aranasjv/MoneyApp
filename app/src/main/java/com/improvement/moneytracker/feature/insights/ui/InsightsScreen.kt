package com.improvement.moneytracker.feature.insights.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.CashflowBarChart
import com.improvement.moneytracker.core.designsystem.CategoryDonutChart
import com.improvement.moneytracker.core.designsystem.CategoryDonutSlice
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.designsystem.NetWorthTrendChart
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.InsightsRange
import com.improvement.moneytracker.core.model.InsightsSegment
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.DailyCalendarSpend
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.ui.components.BudgetStatusBadge
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.MoneyCard
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionHeader
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsRoute(
    contentPadding: PaddingValues = PaddingValues(0.dp),
    initialSegment: InsightsSegment? = null,
    onConsumedInitialSegment: () -> Unit = {},
    onCategoryDrillDown: (categoryId: Long) -> Unit = {},
    onOpenDayInLedger: (epochDay: Long) -> Unit = {},
    onAddTransaction: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    modifier: Modifier = Modifier,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val localSnackbarHostState = remember { SnackbarHostState() }
    val activeSnackbarHostState = snackbarHostState ?: localSnackbarHostState

    LaunchedEffect(initialSegment) {
        if (initialSegment != null) {
            viewModel.selectInitialSegment(initialSegment)
            onConsumedInitialSegment()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is InsightsEffect.ShowSnackbar -> activeSnackbarHostState.showSnackbar(effect.message)
                is InsightsEffect.NavigateToCategoryLedger -> onCategoryDrillDown(effect.categoryId)
                is InsightsEffect.NavigateToDayLedger -> onOpenDayInLedger(effect.epochDay)
                InsightsEffect.OpenAddTransaction -> onAddTransaction()
                InsightsEffect.OpenSettings -> onOpenSettings()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        InsightsScreen(
            uiState = uiState,
            onEvent = viewModel::onEvent,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize()
        )

        if (snackbarHostState == null) {
            SnackbarHost(
                hostState = localSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
    }
}

@VisibleForTesting
@Composable
internal fun InsightsScreen(
    uiState: InsightsUiState,
    onEvent: (InsightsUiEvent) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    when (uiState) {
        InsightsUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Analyzing insights...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is InsightsUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't load insights",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(InsightsUiEvent.Retry) }
                )
            }
        }

        is InsightsUiState.Success -> {
            InsightsSuccessContent(
                state = uiState,
                onEvent = onEvent,
                contentPadding = contentPadding,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun InsightsSuccessContent(
    state: InsightsUiState.Success,
    onEvent: (InsightsUiEvent) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    var showCoachSheet by rememberSaveable { mutableStateOf(false) }

    val listPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 16.dp
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "insights_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Insights",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (state.selectedSegment) {
                                InsightsSegment.SPENDING -> "Category breakdown & finance coach"
                                InsightsSegment.CALENDAR -> "Daily spending heatmap & pace"
                                InsightsSegment.TRENDS -> "Cashflow & net worth trajectory"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MoneyHeaderIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Open settings",
                        onClick = { onEvent(InsightsUiEvent.OpenSettings) }
                    )
                }

                MoneySegmentedControl(
                    options = InsightsSegment.entries.map { it.label },
                    selectedIndex = state.selectedSegment.ordinal,
                    onSelect = { idx ->
                        val segment = InsightsSegment.entries.getOrElse(idx) { InsightsSegment.SPENDING }
                        onEvent(InsightsUiEvent.SelectSegment(segment))
                    }
                )

                if (state.selectedSegment != InsightsSegment.CALENDAR) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InsightsRange.entries.forEach { range ->
                            MoneyFilterPill(
                                label = range.label,
                                selected = state.selectedRange == range,
                                onClick = { onEvent(InsightsUiEvent.SelectRange(range)) }
                            )
                        }
                    }
                }
            }
        }

        when (state.selectedSegment) {
            InsightsSegment.SPENDING -> {
                item(key = "coach_card") {
                    LocalFinanceCoachCard(
                        insight = state.coachInsight,
                        isRefreshing = state.isRefreshingCoach,
                        onOpenFullTips = { showCoachSheet = true }
                    )
                }

                item(key = "mom_savings_strip") {
                    MomAndSavingsStrip(
                        mom = state.spending.momComparison,
                        cashflow = state.spending.currentCashflow,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts
                    )
                }

                item(key = "category_breakdown_card") {
                    CategoryBreakdownCard(
                        breakdown = state.spending.categoryBreakdown,
                        totalSpentMinor = state.spending.totalSpentMinor,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts,
                        onCategoryClick = { categoryId ->
                            onEvent(InsightsUiEvent.CategoryDrillDown(categoryId))
                        },
                        onEmptyAdd = { onEvent(InsightsUiEvent.AddTransaction) }
                    )
                }
            }

            InsightsSegment.CALENDAR -> {
                item(key = "calendar_month_bar") {
                    InsightsMonthHeaderBar(
                        month = state.calendar.selectedMonth,
                        onPrevious = { onEvent(InsightsUiEvent.PreviousMonth) },
                        onNext = { onEvent(InsightsUiEvent.NextMonth) },
                        onJumpToday = { onEvent(InsightsUiEvent.JumpToToday) }
                    )
                }

                item(key = "calendar_heatmap") {
                    MonthlySpendHeatmapCard(
                        selectedMonth = state.calendar.selectedMonth,
                        selectedEpochDay = state.calendar.selectedDateEpochDay,
                        todayEpochDay = state.calendar.todayEpochDay,
                        dailySpends = state.calendar.dailySpends,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts,
                        onSelectDate = { onEvent(InsightsUiEvent.SelectCalendarDate(it)) }
                    )
                }

                item(key = "calendar_day_summary") {
                    SelectedDaySummaryTonalCard(
                        epochDay = state.calendar.selectedDateEpochDay,
                        daySpend = state.calendar.selectedDaySpend,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts,
                        onOpenInLedger = {
                            onEvent(InsightsUiEvent.OpenDayInLedger(state.calendar.selectedDateEpochDay))
                        }
                    )
                }
            }

            InsightsSegment.TRENDS -> {
                item(key = "trends_cashflow") {
                    MoneyCard {
                        SectionHeader(
                            title = "Income vs Expense",
                            subtitle = if (state.trends.cashflowPoints.size >= 2) {
                                "${state.trends.cashflowPoints.size}-cycle cashflow comparison"
                            } else {
                                "Requires at least 2 active cycles"
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        CashflowBarChart(
                            points = state.trends.cashflowPoints,
                            budgetCapMinor = state.trends.monthlyBudgetCapMinor,
                            currencyCode = state.currencyCode,
                            masked = state.hideAmounts,
                            onEmptyAction = { onEvent(InsightsUiEvent.AddTransaction) }
                        )
                    }
                }

                item(key = "trends_net_worth") {
                    MoneyCard {
                        SectionHeader(
                            title = "Net Worth Trend",
                            subtitle = if (state.trends.netWorthPoints.size >= 2) {
                                "Checkpoints across ${state.trends.netWorthPoints.size} cycles"
                            } else {
                                "Requires at least 2 balance checkpoints"
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        NetWorthTrendChart(
                            points = state.trends.netWorthPoints,
                            currencyCode = state.currencyCode,
                            masked = state.hideAmounts,
                            onEmptyAction = { onEvent(InsightsUiEvent.AddTransaction) }
                        )
                    }
                }
            }
        }
    }

    if (showCoachSheet) {
        FinanceCoachSheet(
            insight = state.coachInsight,
            isRefreshing = state.isRefreshingCoach,
            onRefresh = { onEvent(InsightsUiEvent.RefreshCoach) },
            onOpenSettings = {
                showCoachSheet = false
                onEvent(InsightsUiEvent.OpenSettings)
            },
            onDismiss = { showCoachSheet = false }
        )
    }
}

@Composable
private fun LocalFinanceCoachCard(
    insight: FinanceCoachInsight,
    isRefreshing: Boolean,
    onOpenFullTips: () -> Unit
) {
    val sourceBadge = insight.source.coachBadgeLabel()
    MoneyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
                Text(
                    text = "Finance Coach",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = sourceBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = insight.headline,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = insight.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        MoneySecondaryTonalButton(
            onClick = onOpenFullTips,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Open Full Coach Tips",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MomAndSavingsStrip(
    mom: MonthOverMonthComparison,
    cashflow: MonthlyCashflowSummary,
    currencyCode: String,
    hideAmounts: Boolean
) {
    val finance = MaterialTheme.financeColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MoneyCard(modifier = Modifier.weight(1f)) {
            SectionMicroHeader(title = "MoM Spend")
            Spacer(modifier = Modifier.height(6.dp))
            RichCurrencyText(
                amountMinor = mom.currentExpenseMinor,
                currencyCode = currencyCode,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                masked = hideAmounts
            )
            Spacer(modifier = Modifier.height(4.dp))
            val deltaPct = mom.deltaPct
            val deltaText = when {
                deltaPct == null -> "No prior cycle"
                deltaPct > 0.0 -> "+${deltaPct.roundToInt()}% vs last mo"
                deltaPct < 0.0 -> "${deltaPct.roundToInt()}% vs last mo"
                else -> "Even vs last mo"
            }
            val deltaColor = when {
                deltaPct == null -> MaterialTheme.colorScheme.onSurfaceVariant
                deltaPct > 0.0 -> finance.expenseRed
                else -> finance.incomeGreen
            }
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = deltaColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        MoneyCard(modifier = Modifier.weight(1f)) {
            SectionMicroHeader(title = "Savings Rate")
            Spacer(modifier = Modifier.height(6.dp))
            val rateColor = when {
                cashflow.incomeMinor <= 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                cashflow.savingsRatePct >= 20 -> finance.incomeGreen
                cashflow.savingsRatePct >= 0 -> finance.warningAmber
                else -> finance.expenseRed
            }
            Text(
                text = if (cashflow.incomeMinor > 0L) "${cashflow.savingsRatePct}%" else "—",
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = rateColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (cashflow.incomeMinor > 0L) {
                    "Net ${CurrencyFormatter.formatCompactMoney(cashflow.netCashflowMinor, currencyCode, hideAmounts)}"
                } else {
                    "Log income to track"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    breakdown: List<CategorySpendSummary>,
    totalSpentMinor: Long,
    currencyCode: String,
    hideAmounts: Boolean,
    onCategoryClick: (Long) -> Unit,
    onEmptyAdd: () -> Unit
) {
    val fallbackColor = MaterialTheme.colorScheme.primary
    val slices = remember(breakdown, fallbackColor) {
        breakdown.map { item ->
            CategoryDonutSlice(
                id = item.categoryId?.toString() ?: "uncategorized",
                label = item.categoryName,
                amountMinor = item.spentMinor,
                color = parseInsightsHexColor(item.colorHex, fallbackColor)
            )
        }
    }

    MoneyCard {
        SectionHeader(
            title = "Category Breakdown",
            subtitle = if (breakdown.isNotEmpty()) "Tap a category to filter Ledger" else null
        )
        Spacer(modifier = Modifier.height(12.dp))

        CategoryDonutChart(
            slices = slices,
            totalMinor = totalSpentMinor,
            currencyCode = currencyCode,
            masked = hideAmounts,
            onSliceClick = { slice ->
                slice.id.toLongOrNull()?.let(onCategoryClick)
            },
            onEmptyAction = onEmptyAdd
        )

        if (breakdown.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.financeColors.cardBorder)
            Spacer(modifier = Modifier.height(6.dp))

            breakdown.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.financeColors.cardBorder.copy(alpha = 0.6f))
                }
                val dotColor = parseInsightsHexColor(item.colorHex, fallbackColor)
                val pct = (item.percentage * 100f).roundToInt()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = item.categoryId != null) {
                            item.categoryId?.let(onCategoryClick)
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.transactionCount} txn • $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RichCurrencyText(
                            amountMinor = item.spentMinor,
                            currencyCode = currencyCode,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            masked = hideAmounts
                        )
                        if (item.categoryId != null) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open ${item.categoryName} in Ledger",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsMonthHeaderBar(
    month: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit
) {
    val formatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = "Previous month",
                onClick = onPrevious
            )
            Text(
                text = month.format(formatter),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = "Next month",
                onClick = onNext
            )
        }

        MoneyFilterPill(
            label = "Today",
            selected = month == YearMonth.now(),
            onClick = onJumpToday
        )
    }
}

@Composable
private fun MonthlySpendHeatmapCard(
    selectedMonth: YearMonth,
    selectedEpochDay: Long,
    todayEpochDay: Long,
    dailySpends: Map<Long, DailyCalendarSpend>,
    currencyCode: String,
    hideAmounts: Boolean,
    onSelectDate: (Long) -> Unit
) {
    val finance = MaterialTheme.financeColors
    val cells = remember(selectedMonth) {
        CalendarUtils.buildMonthGridCells(selectedMonth, mondayFirst = true)
    }
    val dayHeaders = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }

    MoneyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            dayHeaders.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            cells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        } else {
                            val epochDay = date.toEpochDay()
                            val spend = dailySpends[epochDay]
                            val isSelected = epochDay == selectedEpochDay
                            val isToday = epochDay == todayEpochDay

                            val cellFill = when (spend?.status) {
                                DailySpendStatus.ON_TRACK -> finance.incomeGreen.copy(alpha = 0.16f)
                                DailySpendStatus.NEAR_LIMIT -> finance.warningAmber.copy(alpha = 0.20f)
                                DailySpendStatus.OVER_PACE -> finance.expenseRed.copy(alpha = 0.20f)
                                DailySpendStatus.NO_SPEND,
                                DailySpendStatus.NO_ACTIVITY,
                                null -> MaterialTheme.colorScheme.surface
                            }

                            val borderColor = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isToday -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            }
                            val borderWidth = if (isSelected) 2.dp else 1.dp

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellFill)
                                    .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
                                    .clickable { onSelectDate(epochDay) }
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (spend != null && spend.expenseMinor > 0L) {
                                        Text(
                                            text = CurrencyFormatter.formatCompactMoney(
                                                spend.expenseMinor,
                                                currencyCode,
                                                hideAmounts
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeatmapLegendItem(color = MaterialTheme.colorScheme.surface, label = "None")
            HeatmapLegendItem(color = finance.incomeGreen.copy(alpha = 0.16f), label = "Low")
            HeatmapLegendItem(color = finance.warningAmber.copy(alpha = 0.20f), label = "Med")
            HeatmapLegendItem(color = finance.expenseRed.copy(alpha = 0.20f), label = "High")
        }
    }
}

@Composable
private fun HeatmapLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    RoundedCornerShape(4.dp)
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SelectedDaySummaryTonalCard(
    epochDay: Long,
    daySpend: DailyCalendarSpend?,
    currencyCode: String,
    hideAmounts: Boolean,
    onOpenInLedger: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    }
    val dateLabel = remember(epochDay) {
        LocalDate.ofEpochDay(epochDay).format(dateFormatter)
    }
    val status = daySpend?.status ?: DailySpendStatus.NO_ACTIVITY

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.CardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${daySpend?.transactionCount ?: 0} transaction(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BudgetStatusBadge(status = status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Spent",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RichCurrencyText(
                        amountMinor = daySpend?.expenseMinor ?: 0L,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if ((daySpend?.expenseMinor ?: 0L) > 0L) {
                            finance.expenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        masked = hideAmounts
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Income",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RichCurrencyText(
                        amountMinor = daySpend?.incomeMinor ?: 0L,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if ((daySpend?.incomeMinor ?: 0L) > 0L) {
                            finance.incomeGreen
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        showSign = true,
                        masked = hideAmounts
                    )
                }
            }

            MoneyPrimaryButton(
                onClick = onOpenInLedger,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Open in Ledger",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun parseInsightsHexColor(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLongOrNull(16) ?: return fallback
    return when (clean.length) {
        6 -> Color((0xFF000000L or value).toInt())
        8 -> Color(value.toInt())
        else -> fallback
    }
}
