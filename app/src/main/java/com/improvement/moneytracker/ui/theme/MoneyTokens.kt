package com.improvement.moneytracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Material 3 visual sizing tokens decoupled from the 48.dp minimum accessibility hit-box.
 * Keep visual controls compact while preserving 48.dp touch targets via
 * Modifier.minimumInteractiveComponentSize() or heightIn(min = MinTouchTarget).
 */
@Immutable
object MoneyTokens {
    val MinTouchTarget = 48.dp

    val PrimaryCtaHeight = 44.dp
    val PrimaryCtaCornerRadius = 14.dp

    val FloatingActionHeight = 46.dp
    val FloatingChromeGap = 6.dp

    val SecondaryButtonHeight = 38.dp
    val SecondaryButtonCornerRadius = 12.dp

    val ChipHeight = 32.dp

    val SegmentedContainerHeight = 42.dp
    val SegmentedButtonHeight = 36.dp
    val SegmentedContainerPadding = 3.dp

    val HeaderIconButtonSize = 36.dp
    val HeaderActionHeight = 38.dp

    val NavIndicatorWidth = 56.dp
    val NavIndicatorHeight = 28.dp
    val NavIconSize = 22.dp
    val NavLabelSize = 11.sp

    val ButtonIconSize = 18.dp
    val CardCornerRadius = 20.dp
    val GroupedCardCornerRadius = 18.dp
    val TonalCornerRadius = 14.dp
    val SheetCornerRadius = 24.dp
    val ScrimHeight = 148.dp
}
