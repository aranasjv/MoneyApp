package com.improvement.moneytracker.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.DailySpendStatus
import com.improvement.moneytracker.core.model.ThemeMode
import kotlin.math.PI
import kotlin.math.sin

@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        }.getOrDefault(true)
    }
}

fun pinkHeroGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFFD8E4),
        Color(0xFFFFFFFF)
    )
)

fun darkHeroGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(
        Color(0xFF082B44),
        Color(0xFF0F1623),
        Color(0xFF161F3B)
    )
)

fun lightHeroGradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(
        Color(0xFF9DF7D4),
        Color(0xFFFFFFFF)
    )
)

fun heroGradientForTheme(themeMode: ThemeMode): Brush = when (themeMode) {
    ThemeMode.DARK -> darkHeroGradientBrush()
    ThemeMode.PINK -> pinkHeroGradientBrush()
    ThemeMode.LIGHT -> lightHeroGradientBrush()
}

/**
 * Softly floating pastel sparkles & tiny hearts rendered inside Pink Mode hero cards.
 */
@Composable
fun PinkFloatingSparklesOverlay(modifier: Modifier = Modifier) {
    val animationsEnabled = rememberAnimationsEnabled()
    val phase: Float
    val pulse: Float
    if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "pinkSparkles")
        val animatedPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sparklePhase"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparklePulse"
        )
        phase = animatedPhase
        pulse = animatedPulse
    } else {
        phase = 0.25f
        pulse = 0.9f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val particles = listOf(
            Triple(0.14f, 0.22f, 0.0f),
            Triple(0.32f, 0.72f, 0.22f),
            Triple(0.55f, 0.18f, 0.45f),
            Triple(0.76f, 0.66f, 0.65f),
            Triple(0.88f, 0.28f, 0.12f),
            Triple(0.92f, 0.80f, 0.80f),
            Triple(0.22f, 0.48f, 0.52f)
        )
        particles.forEachIndexed { idx, (fx, baseY, offset) ->
            val p = (phase + offset) % 1f
            val y = ((baseY - p * 0.35f + 1f) % 1f) * size.height
            val x = fx * size.width + sin((p * 2f * PI).toFloat()) * 10f
            val alpha = (0.28f + 0.35f * sin((p * PI).toFloat())).coerceIn(0.1f, 0.65f)
            val r = (if (idx % 2 == 0) 6.5f else 4.8f) * pulse

            if (idx % 3 == 0) {
                drawTinyHeart(
                    center = Offset(x, y),
                    radius = r * 1.15f,
                    color = Color.White.copy(alpha = alpha)
                )
            } else {
                drawFourPointSparkle(
                    center = Offset(x, y),
                    radius = r,
                    color = Color(0xFFFFE4F1).copy(alpha = alpha)
                )
            }
        }
    }
}

private fun DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawTinyHeart(
    center: Offset,
    radius: Float,
    color: Color
) {
    val x = center.x
    val y = center.y
    val path = Path().apply {
        moveTo(x, y + radius * 0.7f)
        cubicTo(x - radius * 1.3f, y - radius * 0.2f, x - radius * 0.65f, y - radius * 1.05f, x, y - radius * 0.35f)
        cubicTo(x + radius * 0.65f, y - radius * 1.05f, x + radius * 1.3f, y - radius * 0.2f, x, y + radius * 0.7f)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Pulsing heart + sparkle badge for Pink Mode headers and encouragement strips.
 */
@Composable
fun PinkCuteMascotBadge(modifier: Modifier = Modifier) {
    val animationsEnabled = rememberAnimationsEnabled()
    val finance = MaterialTheme.financeColors
    val heartScale: Float
    val sparkleRotation: Float
    if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "cuteMascot")
        val animatedScale by transition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "heartBeat"
        )
        val animatedRotation by transition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkleWiggle"
        )
        heartScale = animatedScale
        sparkleRotation = animatedRotation
    } else {
        heartScale = 1f
        sparkleRotation = 0f
    }

    Box(
        modifier = modifier
            .size(34.dp)
            .background(finance.pinkBadgeBg, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = finance.pinkBadgeFg,
            modifier = Modifier
                .size(18.dp)
                .scale(heartScale)
        )
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = finance.goalGold,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(10.dp)
                .graphicsLayer { rotationZ = sparkleRotation }
        )
    }
}

/**
 * Animated encouragement banner shown exclusively in Cute Pink Mode.
 */
@Composable
fun PinkEncouragementBanner(
    spendStatus: DailySpendStatus,
    streakDays: Int = 0,
    modifier: Modifier = Modifier
) {
    val message = when {
        spendStatus == DailySpendStatus.NO_SPEND -> "Zero-spend day so far — your savings vault loves you!"
        spendStatus == DailySpendStatus.ON_TRACK && streakDays >= 3 ->
            "$streakDays-day on-budget streak! Staying effortlessly on pace!"
        spendStatus == DailySpendStatus.ON_TRACK -> "Staying within your daily pace — glowing through this cycle!"
        spendStatus == DailySpendStatus.NEAR_LIMIT -> "Almost at today's allowance — pause & treat yourself tomorrow!"
        spendStatus == DailySpendStatus.OVER_PACE -> "Slightly over today's pace — tomorrow is a fresh reset!"
        else -> "You've got this today — one mindful peso at a time!"
    }
    PinkEncouragementBanner(
        message = message,
        modifier = modifier
    )
}

@Composable
fun PinkEncouragementBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = rememberAnimationsEnabled()
    val finance = MaterialTheme.financeColors
    val bobY = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "pinkBanner")
        val animatedBobY by transition.animateFloat(
            initialValue = -2f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cuteBob"
        )
        animatedBobY
    } else {
        0f
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.GroupedCardCornerRadius),
        color = finance.pinkBannerBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PinkCuteMascotBadge(
                modifier = Modifier.graphicsLayer { translationY = bobY }
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = finance.pinkBannerFg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
