package com.improvement.moneytracker.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import com.improvement.moneytracker.ui.theme.financeColors
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class CategoryDonutSlice(
    val id: String,
    val label: String,
    val amountMinor: Long,
    val color: Color
)

@Immutable
data class CashflowBarPoint(
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long
)

@Immutable
data class NetWorthChartPoint(
    val label: String,
    val netWorthMinor: Long
)

/**
 * Interactive category spending donut chart paired with tappable category breakdown rows.
 */
@Composable
fun CategoryDonutChart(
    slices: List<CategoryDonutSlice>,
    totalMinor: Long,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    onSliceClick: ((CategoryDonutSlice) -> Unit)? = null,
    onEmptyAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeSlices = slices.filter { it.amountMinor > 0L }
    if (activeSlices.isEmpty() || totalMinor <= 0L) {
        EmptyStatePanel(
            icon = Icons.Rounded.PieChart,
            title = "No spending breakdown yet",
            subtitle = "Log expenses in this period to visualize category shares.",
            actionLabel = if (onEmptyAction != null) "Log Expense" else null,
            onAction = onEmptyAction,
            modifier = modifier
        )
        return
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val safeTotal = totalMinor.coerceAtLeast(1L).toFloat()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                val stroke = 16.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke)
                )
                var startAngle = -90f
                val gapDegrees = if (activeSlices.size > 1) 2.5f else 0f
                activeSlices.forEach { slice ->
                    val sweep = (slice.amountMinor / safeTotal) * 360f
                    val drawSweep = (sweep - gapDegrees).coerceAtLeast(2f)
                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyFormatter.formatCompactMoney(totalMinor, currencyCode, masked),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            activeSlices.take(5).forEach { slice ->
                val pct = ((slice.amountMinor / safeTotal) * 100f).roundToInt()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (onSliceClick != null) {
                                Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSliceClick(slice) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RichCurrencyText(
                            amountMinor = slice.amountMinor,
                            currencyCode = currencyCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            masked = masked
                        )
                    }
                }
            }
        }
    }
}

/**
 * Paired Income vs Expense bar chart with optional dashed monthly budget cap line
 * and theme-aware semantic legend. Guards < 2 points with EmptyStatePanel.
 */
@Composable
fun CashflowBarChart(
    points: List<CashflowBarPoint>,
    budgetCapMinor: Long? = null,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    onEmptyAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        EmptyStatePanel(
            icon = Icons.Rounded.BarChart,
            title = "Not enough cashflow history yet",
            subtitle = "Log transactions across at least 2 periods to plot Income vs Expense trends.",
            actionLabel = if (onEmptyAction != null) "Log Transaction" else null,
            onAction = onEmptyAction,
            modifier = modifier
        )
        return
    }

    val finance = MaterialTheme.financeColors
    val capLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    val maxVal = maxOf(
        points.maxOfOrNull { max(it.incomeMinor, it.expenseMinor) } ?: 1L,
        budgetCapMinor ?: 0L,
        1L
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MoneyTokens.TonalCornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Peak ${CurrencyFormatter.formatCompactMoney(maxVal, currencyCode, masked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (budgetCapMinor != null && budgetCapMinor > 0L) {
                Text(
                    text = "Cap ${CurrencyFormatter.formatCompactMoney(budgetCapMinor, currencyCode, masked)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            if (budgetCapMinor != null && budgetCapMinor > 0L) {
                val capRatio = (budgetCapMinor.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .align(Alignment.TopCenter)
                ) {
                    val y = size.height * (1f - capRatio)
                    drawLine(
                        color = capLineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEach { point ->
                    val incFrac = (point.incomeMinor.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                    val expFrac = (point.expenseMinor.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .height(92.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .fillMaxHeight(if (point.incomeMinor > 0L) incFrac else 0.03f)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 5.dp,
                                                topEnd = 5.dp,
                                                bottomStart = 2.dp,
                                                bottomEnd = 2.dp
                                            )
                                        )
                                        .background(finance.incomeGreen)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .fillMaxHeight(if (point.expenseMinor > 0L) expFrac else 0.03f)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 5.dp,
                                                topEnd = 5.dp,
                                                bottomStart = 2.dp,
                                                bottomEnd = 2.dp
                                            )
                                        )
                                        .background(finance.expenseRed)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = finance.incomeGreen, label = "Income")
            ChartLegendDot(color = finance.expenseRed, label = "Expense")
            if (budgetCapMinor != null && budgetCapMinor > 0L) {
                ChartLegendDash(color = capLineColor, label = "Budget Cap")
            }
        }
    }
}

/**
 * Net Worth trend line chart combining snapshot points (savingsTeal dots), primary curve,
 * and optional dashed goal target line. Guards < 2 points with EmptyStatePanel.
 */
@Composable
fun NetWorthTrendChart(
    points: List<NetWorthChartPoint>,
    targetMinor: Long? = null,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    onEmptyAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        EmptyStatePanel(
            icon = Icons.AutoMirrored.Rounded.ShowChart,
            title = "Not enough net worth snapshots yet",
            subtitle = "Track balances over at least 2 checkpoints to plot your net worth curve.",
            actionLabel = if (onEmptyAction != null) "Add Wallet" else null,
            onAction = onEmptyAction,
            modifier = modifier
        )
        return
    }

    val finance = MaterialTheme.financeColors
    val lineColor = MaterialTheme.colorScheme.primary
    val dotColor = finance.savingsTeal
    val dotCenterColor = MaterialTheme.colorScheme.surfaceContainerLow
    val targetLineColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val allValues = buildList {
        points.forEach { add(it.netWorthMinor.toFloat()) }
        if (targetMinor != null) add(targetMinor.toFloat())
    }
    val rawMin = allValues.minOrNull() ?: 0f
    val rawMax = allValues.maxOrNull() ?: 1f
    val padding = max(50_000f, (rawMax - rawMin) * 0.2f)
    val yMin = rawMin - padding
    val yMax = rawMax + padding
    val ySpan = max(1f, yMax - yMin)

    val firstLabel = points.first().label
    val lastLabel = points.last().label

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MoneyTokens.TonalCornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Max ${CurrencyFormatter.formatCompactMoney(yMax.toLong(), currencyCode, masked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (targetMinor != null) {
                Text(
                    text = "Target ${CurrencyFormatter.formatCompactMoney(targetMinor, currencyCode, masked)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        ) {
            val padX = 10.dp.toPx()
            val padY = 10.dp.toPx()
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

            fun mapY(v: Float): Float {
                val frac = ((v - yMin) / ySpan).coerceIn(0f, 1f)
                return padY + usableH * (1f - frac)
            }

            fun mapX(idx: Int, count: Int): Float {
                if (count <= 1) return padX + usableW / 2f
                return padX + usableW * (idx.toFloat() / (count - 1).toFloat())
            }

            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = padY + frac * usableH
                drawLine(
                    color = gridColor,
                    start = Offset(padX, y),
                    end = Offset(padX + usableW, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (targetMinor != null) {
                val targetY = mapY(targetMinor.toFloat())
                drawLine(
                    color = targetLineColor,
                    start = Offset(padX, targetY),
                    end = Offset(padX + usableW, targetY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            }

            val trendPath = Path().apply {
                points.forEachIndexed { idx, pt ->
                    val x = mapX(idx, points.size)
                    val y = mapY(pt.netWorthMinor.toFloat())
                    if (idx == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                path = trendPath,
                color = lineColor,
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            points.forEachIndexed { idx, pt ->
                val center = Offset(mapX(idx, points.size), mapY(pt.netWorthMinor.toFloat()))
                drawCircle(
                    color = dotColor,
                    radius = 4.5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = dotCenterColor,
                    radius = 2.dp.toPx(),
                    center = center
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Min ${CurrencyFormatter.formatCompactMoney(yMin.toLong(), currencyCode, masked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (firstLabel == lastLabel) firstLabel else "$firstLabel – $lastLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendLine(color = lineColor, label = "Net Worth")
            ChartLegendDot(color = dotColor, label = "Checkpoints")
            if (targetMinor != null) {
                ChartLegendDash(color = targetLineColor, label = "Target")
            }
        }
    }
}

@Composable
private fun ChartLegendLine(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChartLegendDash(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(14.dp)
                .height(3.dp)
        ) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(name = "MoneyCharts Light", showBackground = true)
@Composable
private fun MoneyChartsLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CashflowBarChart(
                    points = listOf(
                        CashflowBarPoint("Sep", 4_500_000L, 2_600_000L),
                        CashflowBarPoint("Oct", 4_500_000L, 2_900_000L),
                        CashflowBarPoint("Nov", 4_500_000L, 2_300_000L),
                        CashflowBarPoint("Dec", 4_500_000L, 1_900_000L)
                    ),
                    budgetCapMinor = 2_400_000L
                )
                NetWorthTrendChart(
                    points = listOf(
                        NetWorthChartPoint("Sep", 7_000_000L),
                        NetWorthChartPoint("Oct", 7_400_000L),
                        NetWorthChartPoint("Nov", 7_800_000L),
                        NetWorthChartPoint("Dec", 8_100_000L)
                    ),
                    targetMinor = 9_500_000L
                )
            }
        }
    }
}
