package com.improvement.moneytracker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Unified Soft-UI card container with crisp hairline border and consistent 20.dp corners.
 * Enforce flat containment: never nest MoneyCard inside MoneyCard.
 */
@Composable
fun MoneyCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.financeColors.cardBorder,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    elevation: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(MoneyTokens.CardCornerRadius)
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val cardElevation = CardDefaults.cardElevation(defaultElevation = elevation)
    val border = BorderStroke(1.dp, borderColor)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = colors,
            elevation = cardElevation,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = colors,
            elevation = cardElevation,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Grouped card container (18.dp rounded card) paired with [GroupedCardDivider] for flat
 * list items separated by inset hairline dividers without card-in-card nesting.
 */
@Composable
fun GroupedCardContainer(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.financeColors.cardBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.GroupedCardCornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun GroupedCardDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 1.dp,
        color = MaterialTheme.financeColors.cardBorder
    )
}

/**
 * Primary / Hero CTA (44.dp visual height, 14.dp corners) preserving a 48.dp touch target.
 */
@Composable
fun MoneyPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = MoneyTokens.PrimaryCtaHeight,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(height),
        shape = RoundedCornerShape(MoneyTokens.PrimaryCtaCornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        content = content
    )
}

/**
 * Borderless tonal secondary button (38.dp visual height) preserving a 48.dp touch target.
 */
@Composable
fun MoneySecondaryTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pillShape: Boolean = false,
    height: Dp = MoneyTokens.SecondaryButtonHeight,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable RowScope.() -> Unit
) {
    val shape: Shape = if (pillShape) {
        CircleShape
    } else {
        RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius)
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(height),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        content = content
    )
}

/**
 * Compact 32.dp pill chip with automatic 48.dp hit target and borderless tonal styling.
 */
@Composable
fun MoneyFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(MoneyTokens.ChipHeight),
        shape = CircleShape,
        color = bgColor,
        contentColor = fgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sleek 36.dp header/action icon button centered inside a 48.dp touch target.
 */
@Composable
fun MoneyHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(MoneyTokens.HeaderIconButtonSize),
        shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(MoneyTokens.ButtonIconSize)
            )
        }
    }
}

/**
 * Compact segmented switcher: 42.dp outer track with 36.dp inner pill segments.
 */
@Composable
fun MoneySegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(MoneyTokens.SegmentedContainerHeight),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(MoneyTokens.SegmentedContainerPadding),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(MoneyTokens.SegmentedButtonHeight)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent
                        )
                        .clickable(role = Role.Tab) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun SectionMicroHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BudgetStatusBadge(
    status: DailySpendStatus,
    modifier: Modifier = Modifier
) {
    val finance = MaterialTheme.financeColors
    val visual = when (status) {
        DailySpendStatus.NO_SPEND -> StatusBadgeVisual(
            label = "No Spend",
            containerColor = finance.savingsTeal.copy(alpha = 0.16f),
            contentColor = finance.savingsTeal,
            icon = Icons.Rounded.Savings
        )
        DailySpendStatus.ON_TRACK -> StatusBadgeVisual(
            label = "On Track",
            containerColor = finance.incomeGreen.copy(alpha = 0.16f),
            contentColor = finance.incomeGreen,
            icon = Icons.Rounded.CheckCircle
        )
        DailySpendStatus.NEAR_LIMIT -> StatusBadgeVisual(
            label = "Near Limit",
            containerColor = finance.warningAmber.copy(alpha = 0.16f),
            contentColor = finance.warningAmber,
            icon = Icons.AutoMirrored.Rounded.TrendingUp
        )
        DailySpendStatus.OVER_PACE -> StatusBadgeVisual(
            label = "Over Pace",
            containerColor = finance.expenseRed.copy(alpha = 0.16f),
            contentColor = finance.expenseRed,
            icon = Icons.Rounded.WarningAmber
        )
        DailySpendStatus.NO_ACTIVITY -> StatusBadgeVisual(
            label = "No Activity",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Rounded.HourglassTop
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = visual.containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = visual.label,
                tint = visual.contentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = visual.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = visual.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class StatusBadgeVisual(
    val label: String,
    val containerColor: Color,
    val contentColor: Color,
    val icon: ImageVector
)

/**
 * Animated daily Safe-to-Spend or monthly budget ring matching BodyApp's BodyCalorieRing
 * sweep semantics (spent / allowance) and "₱X left today" center display.
 */
@Composable
fun SafeToSpendRing(
    spentMinor: Long,
    allowanceMinor: Long,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    status: DailySpendStatus? = null,
    centerSubtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val finance = MaterialTheme.financeColors
    val safeAllowance = allowanceMinor.coerceAtLeast(1L)
    val safeSpent = spentMinor.coerceAtLeast(0L)
    val rawRatio = safeSpent.toFloat() / safeAllowance.toFloat()
    val animatedSweepRatio by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "safeToSpendRingSweep"
    )

    val effectiveStatus = status ?: when {
        safeSpent <= 0L -> DailySpendStatus.NO_SPEND
        rawRatio > 1f -> DailySpendStatus.OVER_PACE
        rawRatio >= 0.8f -> DailySpendStatus.NEAR_LIMIT
        else -> DailySpendStatus.ON_TRACK
    }

    val (ringPrimary, ringSecondary, statusColor) = when (effectiveStatus) {
        DailySpendStatus.NO_SPEND -> Triple(
            MaterialTheme.colorScheme.primary,
            finance.savingsTeal,
            finance.savingsTeal
        )
        DailySpendStatus.ON_TRACK -> Triple(
            finance.incomeGreen,
            MaterialTheme.colorScheme.primary,
            finance.incomeGreen
        )
        DailySpendStatus.NEAR_LIMIT -> Triple(
            finance.warningAmber,
            finance.incomeGreen,
            finance.warningAmber
        )
        DailySpendStatus.OVER_PACE -> Triple(
            finance.expenseRed,
            finance.warningAmber,
            finance.expenseRed
        )
        DailySpendStatus.NO_ACTIVITY -> Triple(
            MaterialTheme.colorScheme.outline,
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val diffMinor = safeAllowance - safeSpent
    val isOver = diffMinor < 0L
    val centerAmountMinor = if (isOver) -diffMinor else diffMinor
    val statusLine = centerSubtitle ?: if (isOver) "over pace" else "left today"
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier.size(136.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            val strokeWidth = 12.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (animatedSweepRatio > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ringPrimary, ringSecondary, ringPrimary)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedSweepRatio,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            RichCurrencyText(
                amountMinor = centerAmountMinor,
                currencyCode = currencyCode,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                masked = masked
            )
            Text(
                text = "of ${CurrencyFormatter.formatCompactMoney(safeAllowance, currencyCode, masked)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CategoryProgressBar(
    label: String,
    spentMinor: Long,
    limitMinor: Long,
    accentColor: Color,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    warningThresholdPct: Int = 80,
    modifier: Modifier = Modifier
) {
    val finance = MaterialTheme.financeColors
    val safeLimit = limitMinor.coerceAtLeast(1L)
    val safeSpent = spentMinor.coerceAtLeast(0L)
    val rawRatio = safeSpent.toFloat() / safeLimit.toFloat()
    val progress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "categoryProgress_$label"
    )
    val pct = (rawRatio * 100f).roundToInt()
    val barColor = when {
        safeSpent > safeLimit -> finance.expenseRed
        pct >= warningThresholdPct -> finance.warningAmber
        else -> accentColor
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                        .background(barColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${CurrencyFormatter.formatMoney(safeSpent, currencyCode, masked = masked)} / ${
                    CurrencyFormatter.formatMoney(safeLimit, currencyCode, masked = masked)
                }",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (safeSpent > safeLimit) finance.expenseRed else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = barColor,
            trackColor = barColor.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round
        )
    }
}

object CurrencyFormatter {
    fun symbolFor(currencyCode: String): String = when (currencyCode.uppercase(Locale.US)) {
        "PHP" -> "₱"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        "SGD" -> "S$"
        else -> "$currencyCode "
    }

    fun formatMoney(
        amountMinor: Long,
        currencyCode: String = "PHP",
        showSign: Boolean = false,
        explicitSign: String? = null,
        masked: Boolean = false,
        includeDecimals: Boolean = false
    ): String {
        val symbol = symbolFor(currencyCode)
        val sign = when {
            explicitSign != null -> explicitSign
            showSign && amountMinor > 0L -> "+"
            amountMinor < 0L -> "-"
            else -> ""
        }
        if (masked) {
            return "$sign$symbol•••••"
        }
        val absMinor = abs(amountMinor)
        val major = absMinor / 100L
        val cents = (absMinor % 100L).toInt()
        val intFormatter = NumberFormat.getIntegerInstance(Locale.US)
        val numberPart = if (includeDecimals || cents != 0) {
            "${intFormatter.format(major)}.${cents.toString().padStart(2, '0')}"
        } else {
            intFormatter.format(major)
        }
        return "$sign$symbol$numberPart"
    }

    fun formatCompactMoney(
        amountMinor: Long,
        currencyCode: String = "PHP",
        masked: Boolean = false
    ): String {
        val symbol = symbolFor(currencyCode)
        if (masked) return "$symbol••••"
        val major = abs(amountMinor) / 100.0
        val sign = if (amountMinor < 0L) "-" else ""
        return when {
            major >= 1_000_000.0 -> "$sign$symbol${String.format(Locale.US, "%.1fM", major / 1_000_000.0)}"
            major >= 10_000.0 -> "$sign$symbol${String.format(Locale.US, "%.1fk", major / 1_000.0)}"
            else -> formatMoney(amountMinor, currencyCode, masked = false, includeDecimals = false)
        }
    }
}

/**
 * Renders currency amounts with a slightly smaller, softly muted currency symbol (0.82em, 0.75 alpha)
 * and tabular numerals (`tnum`) so currency columns align cleanly.
 */
@Composable
fun RichCurrencyText(
    amountMinor: Long,
    currencyCode: String = "PHP",
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Bold,
    showSign: Boolean = false,
    explicitSign: String? = null,
    masked: Boolean = false,
    includeDecimals: Boolean = false,
    modifier: Modifier = Modifier
) {
    val symbol = CurrencyFormatter.symbolFor(currencyCode)
    val sign = when {
        explicitSign != null -> explicitSign
        showSign && amountMinor > 0L -> "+"
        amountMinor < 0L -> "-"
        else -> ""
    }
    val numericPart = if (masked) {
        "•••••"
    } else {
        val absMinor = abs(amountMinor)
        val major = absMinor / 100L
        val cents = (absMinor % 100L).toInt()
        val intFormatter = NumberFormat.getIntegerInstance(Locale.US)
        if (includeDecimals || cents != 0) {
            "${intFormatter.format(major)}.${cents.toString().padStart(2, '0')}"
        } else {
            intFormatter.format(major)
        }
    }

    val text = buildAnnotatedString {
        if (sign.isNotEmpty()) {
            append(sign)
        }
        withStyle(
            SpanStyle(
                fontSize = 0.82.em,
                color = color.copy(alpha = 0.75f),
                fontWeight = fontWeight
            )
        ) {
            append(symbol)
        }
        append(numericPart)
    }

    Text(
        text = text,
        style = style.copy(fontFeatureSettings = "tnum"),
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Flat wallet tile featuring a 3.dp left brand accent bar, accent dot, and RichCurrencyText.
 */
@Composable
fun WalletBrandCard(
    name: String,
    typeLabel: String,
    balanceMinor: Long,
    accentColor: Color,
    currencyCode: String = "PHP",
    masked: Boolean = false,
    isLiability: Boolean = false,
    excludedFromSafeToSpend: Boolean = false,
    subtitle: String? = null,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val finance = MaterialTheme.financeColors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, finance.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val metaText = buildString {
                        append(typeLabel)
                        if (excludedFromSafeToSpend) append(" • Excluded")
                        if (!subtitle.isNullOrBlank()) append(" • $subtitle")
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RichCurrencyText(
                        amountMinor = balanceMinor,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isLiability && balanceMinor > 0L) {
                            finance.expenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        explicitSign = if (isLiability && balanceMinor > 0L) "-" else null,
                        masked = masked
                    )
                    if (!trailingActionLabel.isNullOrBlank() && onTrailingAction != null) {
                        MoneyFilterPill(
                            label = trailingActionLabel,
                            selected = true,
                            onClick = onTrailingAction
                        )
                    }
                }
            }
        }
    }
}

/**
 * 148.dp vertical gradient fade scrim placed behind the floating thumb-zone bar & nav pill
 * so scrolling lists fade smoothly beneath floating chrome.
 */
@Composable
fun BottomScrollFadeScrim(
    modifier: Modifier = Modifier,
    height: Dp = MoneyTokens.ScrimHeight,
    scrimColor: Color = MaterialTheme.colorScheme.background
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        scrimColor.copy(alpha = 0.78f),
                        scrimColor.copy(alpha = 0.96f)
                    )
                )
            )
    )
}

/**
 * Standardized MoneyTracker ModalBottomSheet shell:
 * 24.dp top radius, sticky header + divider -> scrollable body -> divider + sticky footer
 * with navigationBarsPadding() and imePadding().
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyModalBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(
            topStart = MoneyTokens.SheetCornerRadius,
            topEnd = MoneyTokens.SheetCornerRadius
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (headerTrailing != null) {
                        headerTrailing()
                    }
                    MoneyHeaderIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close $title",
                        onClick = onDismiss
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.financeColors.cardBorder)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )

            if (footer != null) {
                HorizontalDivider(color = MaterialTheme.financeColors.cardBorder)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    footer()
                }
            }
        }
    }
}
