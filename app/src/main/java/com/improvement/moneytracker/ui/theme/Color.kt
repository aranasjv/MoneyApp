package com.improvement.moneytracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Athletic Emerald / Teal Primary Palette (Light)
val EmeraldPrimaryLight = Color(0xFF006C51)
val OnEmeraldPrimaryLight = Color(0xFFFFFFFF)
val EmeraldPrimaryContainerLight = Color(0xFF9DF7D4)
val OnEmeraldPrimaryContainerLight = Color(0xFF002116)

// Glacier Sky Primary Palette (Dark)
val EmeraldPrimaryDark = Color(0xFF38BDF8)
val OnEmeraldPrimaryDark = Color(0xFF031926)
val EmeraldPrimaryContainerDark = Color(0xFF0C2E4A)
val OnEmeraldPrimaryContainerDark = Color(0xFFBAE6FD)

// Crisp Slate / Soft Indigo Secondary Palette
val SlateSecondaryLight = Color(0xFF476258)
val OnSlateSecondaryLight = Color(0xFFFFFFFF)
val SlateSecondaryContainerLight = Color(0xFFCDE9DD)
val OnSlateSecondaryContainerLight = Color(0xFF072018)

val SlateSecondaryDark = Color(0xFF818CF8)
val OnSlateSecondaryDark = Color(0xFF11153A)
val SlateSecondaryContainerDark = Color(0xFF1F2752)
val OnSlateSecondaryContainerDark = Color(0xFFE0E7FF)

// Vibrant Coral / Rose Tertiary Palette
val CoralTertiaryLight = Color(0xFFB84C27)
val OnCoralTertiaryLight = Color(0xFFFFFFFF)
val CoralTertiaryContainerLight = Color(0xFFFFDBD0)
val OnCoralTertiaryContainerLight = Color(0xFF3B0D00)

val CoralTertiaryDark = Color(0xFFFB7185)
val OnCoralTertiaryDark = Color(0xFF3D0614)
val CoralTertiaryContainerDark = Color(0xFF4C1121)
val OnCoralTertiaryContainerDark = Color(0xFFFFE4E6)

// Error Palette
val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)

val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)

// Crisp Athletic Neutrals (Light) — subtle cool canvas so white cards pop cleanly
val BackgroundLight = Color(0xFFF3F7F5)
val OnBackgroundLight = Color(0xFF141B18)
val SurfaceLight = Color(0xFFF3F7F5)
val OnSurfaceLight = Color(0xFF141B18)
val SurfaceVariantLight = Color(0xFFD9E3DD)
val OnSurfaceVariantLight = Color(0xFF3B4742)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFFFFFFF)
val SurfaceContainerLight = Color(0xFFEBEFF0)
val SurfaceContainerHighLight = Color(0xFFE2E8E5)
val SurfaceContainerHighestLight = Color(0xFFD9E0DC)
val OutlineLight = Color(0xFF6A7570)
val OutlineVariantLight = Color(0xFFDDE5E1)

// Glacier Sky & Deep Navy Neutrals (Dark) — WCAG AA+ surface separation
val BackgroundDark = Color(0xFF070B12)
val OnBackgroundDark = Color(0xFFF8FAFC)
val SurfaceDark = Color(0xFF070B12)
val OnSurfaceDark = Color(0xFFF8FAFC)
val SurfaceVariantDark = Color(0xFF1B263B)
val OnSurfaceVariantDark = Color(0xFF8FA2BE)
val SurfaceContainerLowestDark = Color(0xFF0B111C)
val SurfaceContainerLowDark = Color(0xFF0F1623)
val SurfaceContainerDark = Color(0xFF141D2E)
val SurfaceContainerHighDark = Color(0xFF1A2538)
val SurfaceContainerHighestDark = Color(0xFF223047)
val OutlineDark = Color(0xFF475569)
val OutlineVariantDark = Color(0xFF182234)

// Rose / Pink Mode Palette
val RosePinkPrimary = Color(0xFFC2185B)
val OnRosePinkPrimary = Color(0xFFFFFFFF)
val RosePinkPrimaryContainer = Color(0xFFFFD8E4)
val OnRosePinkPrimaryContainer = Color(0xFF3E001D)

val BlushSecondary = Color(0xFF7D5260)
val OnBlushSecondary = Color(0xFFFFFFFF)
val BlushSecondaryContainer = Color(0xFFFFD9E3)
val OnBlushSecondaryContainer = Color(0xFF31101D)

val BerryTertiary = Color(0xFF9C4146)
val OnBerryTertiary = Color(0xFFFFFFFF)
val BerryTertiaryContainer = Color(0xFFFFDAD9)
val OnBerryTertiaryContainer = Color(0xFF40000A)

val BackgroundPink = Color(0xFFFFF4F8)
val OnBackgroundPink = Color(0xFF26141C)
val SurfacePink = Color(0xFFFFF4F8)
val OnSurfacePink = Color(0xFF26141C)
val SurfaceVariantPink = Color(0xFFF3DDE5)
val OnSurfaceVariantPink = Color(0xFF563B46)
val SurfaceContainerLowestPink = Color(0xFFFFFFFF)
val SurfaceContainerLowPink = Color(0xFFFFFFFF)
val SurfaceContainerPink = Color(0xFFFDE6EF)
val SurfaceContainerHighPink = Color(0xFFF9D8E5)
val SurfaceContainerHighestPink = Color(0xFFF3CCDC)
val OutlinePink = Color(0xFF8A6875)
val OutlineVariantPink = Color(0xFFEFE0E7)

@Immutable
data class FinanceColorPalette(
    val incomeGreen: Color,
    val expenseRed: Color,
    val transferBlue: Color,
    val warningAmber: Color,
    val savingsTeal: Color,
    val goalGold: Color,
    val cardBorder: Color,
    val pinkBannerBg: Color,
    val pinkBannerFg: Color,
    val pinkBadgeBg: Color,
    val pinkBadgeFg: Color
)

val LightFinancePalette = FinanceColorPalette(
    incomeGreen = Color(0xFF15803D),
    expenseRed = Color(0xFFDC2626),
    transferBlue = Color(0xFF1D4ED8),
    warningAmber = Color(0xFFD97706),
    savingsTeal = Color(0xFF0891B2),
    goalGold = Color(0xFFCA8A04),
    cardBorder = OutlineVariantLight.copy(alpha = 0.72f),
    pinkBannerBg = Color(0xFFFFE4F0),
    pinkBannerFg = Color(0xFF831843),
    pinkBadgeBg = Color(0xFFFFD8EA),
    pinkBadgeFg = Color(0xFFDB2777)
)

val DarkFinancePalette = FinanceColorPalette(
    incomeGreen = Color(0xFF34D399),
    expenseRed = Color(0xFFF43F5E),
    transferBlue = Color(0xFF38BDF8),
    warningAmber = Color(0xFFFBBF24),
    savingsTeal = Color(0xFF22D3EE),
    goalGold = Color(0xFFFBBF24),
    cardBorder = Color.White.copy(alpha = 0.08f),
    pinkBannerBg = Color(0xFF3A1226),
    pinkBannerFg = Color(0xFFFFD8EA),
    pinkBadgeBg = Color(0xFF531836),
    pinkBadgeFg = Color(0xFFF472B6)
)

val PinkFinancePalette = FinanceColorPalette(
    incomeGreen = Color(0xFF15803D),
    expenseRed = Color(0xFFBE123C),
    transferBlue = Color(0xFF2563EB),
    warningAmber = Color(0xFFD97706),
    savingsTeal = Color(0xFF0E7490),
    goalGold = Color(0xFFCA8A04),
    cardBorder = OutlineVariantPink.copy(alpha = 0.85f),
    pinkBannerBg = Color(0xFFFFE4F0),
    pinkBannerFg = Color(0xFF831843),
    pinkBadgeBg = Color(0xFFFFD8EA),
    pinkBadgeFg = Color(0xFFDB2777)
)
