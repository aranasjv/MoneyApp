package com.improvement.moneytracker.feature.plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun WalletDetailSheet(
    walletWithBalance: WalletWithBalance,
    currencyCode: String,
    hideAmounts: Boolean,
    onReconcile: (walletId: Long, targetBalanceMinor: Long, note: String) -> Unit,
    onEdit: () -> Unit,
    onPayCard: ((walletId: Long, owedMinor: Long) -> Unit)? = null,
    onArchive: (walletId: Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wallet = walletWithBalance.wallet
    val finance = MaterialTheme.financeColors
    val accent = parseHexColorOrDefault(wallet.colorHex, MaterialTheme.colorScheme.primary)

    val initialTargetInput = remember(wallet.id, walletWithBalance.currentBalanceMinor) {
        val minor = walletWithBalance.currentBalanceMinor
        val sign = if (minor < 0L) "-" else ""
        sign + ExpressionEvaluator.formatMinorAsInput(minor)
    }
    var targetBalanceText by rememberSaveable(wallet.id) { mutableStateOf(initialTargetInput) }
    var reconcileNote by rememberSaveable(wallet.id) { mutableStateOf("") }

    val parsedTargetMinor = remember(targetBalanceText) {
        parseSignedMinorOrNull(targetBalanceText)
    }
    val deltaMinor = parsedTargetMinor?.let { it - walletWithBalance.currentBalanceMinor }

    MoneyModalBottomSheet(
        title = wallet.name,
        subtitle = wallet.type.label,
        onDismiss = onDismiss,
        modifier = modifier,
        headerTrailing = {
            MoneySecondaryTonalButton(
                onClick = onEdit,
                height = MoneyTokens.HeaderIconButtonSize
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit wallet",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Edit",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneySecondaryTonalButton(
                    onClick = {
                        onArchive(wallet.id)
                        onDismiss()
                    },
                    height = MoneyTokens.PrimaryCtaHeight,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Archive",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                MoneyPrimaryButton(
                    onClick = {
                        val target = parsedTargetMinor ?: return@MoneyPrimaryButton
                        onReconcile(
                            wallet.id,
                            target,
                            reconcileNote.ifBlank { "Balance reconciliation" }
                        )
                        onDismiss()
                    },
                    enabled = parsedTargetMinor != null && deltaMinor != 0L,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(
                        text = "Reconcile Balance",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = if (wallet.type == WalletType.CREDIT_CARD) "Current Balance" else "Available Balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RichCurrencyText(
                        amountMinor = if (wallet.type == WalletType.CREDIT_CARD && walletWithBalance.liabilityOwedMinor > 0L) {
                            walletWithBalance.liabilityOwedMinor
                        } else {
                            walletWithBalance.currentBalanceMinor
                        },
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (walletWithBalance.liabilityOwedMinor > 0L) {
                            finance.expenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        explicitSign = if (walletWithBalance.liabilityOwedMinor > 0L) "-" else null,
                        masked = hideAmounts
                    )
                }

                HorizontalDivider(color = finance.cardBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Cycle Inflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RichCurrencyText(
                            amountMinor = walletWithBalance.monthInflowMinor,
                            currencyCode = currencyCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = finance.incomeGreen,
                            showSign = true,
                            masked = hideAmounts
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Cycle Outflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RichCurrencyText(
                            amountMinor = walletWithBalance.monthOutflowMinor,
                            currencyCode = currencyCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = finance.expenseRed,
                            explicitSign = if (walletWithBalance.monthOutflowMinor > 0L) "-" else null,
                            masked = hideAmounts
                        )
                    }
                }

                if (wallet.type == WalletType.CREDIT_CARD) {
                    HorizontalDivider(color = finance.cardBorder)
                    val limitMinor = wallet.creditLimitMinor ?: 0L
                    val utilPct = walletWithBalance.utilizationPct
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Utilization ($utilPct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (limitMinor > 0L) {
                                Text(
                                    text = "Limit ${CurrencyFormatter.formatMoney(limitMinor, currencyCode, masked = hideAmounts)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (utilPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = when {
                                utilPct >= 75 -> finance.expenseRed
                                utilPct >= 30 -> finance.warningAmber
                                else -> accent
                            },
                            trackColor = accent.copy(alpha = 0.16f),
                            strokeCap = StrokeCap.Round
                        )
                        val scheduleText = buildString {
                            wallet.statementDay?.let { append("Statement ${formatOrdinalDay(it)}") }
                            if (wallet.statementDay != null && wallet.dueDay != null) append("  •  ")
                            wallet.dueDay?.let { append("Due ${formatOrdinalDay(it)}") }
                        }
                        if (scheduleText.isNotBlank()) {
                            Text(
                                text = scheduleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (onPayCard != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            MoneySecondaryTonalButton(
                                onClick = {
                                    onDismiss()
                                    onPayCard(wallet.id, walletWithBalance.liabilityOwedMinor)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Payment,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pay Card",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusChip(
                text = if (wallet.includeInSafeToSpend) "In Safe-to-Spend" else "Excluded from Safe-to-Spend",
                modifier = Modifier.weight(1f)
            )
            StatusChip(
                text = if (wallet.includeInNetWorth) "In Net Worth" else "Excluded from Net Worth",
                modifier = Modifier.weight(1f)
            )
        }

        SectionMicroHeader(title = "Reconcile Balance")

        OutlinedTextField(
            value = targetBalanceText,
            onValueChange = { targetBalanceText = it },
            label = {
                Text(
                    if (wallet.type == WalletType.CREDIT_CARD) {
                        "Actual Balance (${CurrencyFormatter.symbolFor(currencyCode)}, use - if owed)"
                    } else {
                        "Actual Balance (${CurrencyFormatter.symbolFor(currencyCode)})"
                    }
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = reconcileNote,
            onValueChange = { reconcileNote = it },
            label = { Text("Reconciliation note (optional)") },
            placeholder = { Text("e.g. Verified bank statement") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (deltaMinor != null) {
            val deltaLabel = when {
                deltaMinor == 0L -> "Matches current balance — no adjustment needed."
                deltaMinor > 0L -> "Will log +${CurrencyFormatter.formatMoney(deltaMinor, currencyCode, masked = hideAmounts)} adjustment."
                else -> "Will log ${CurrencyFormatter.formatMoney(deltaMinor, currencyCode, masked = hideAmounts)} adjustment."
            }
            Text(
                text = deltaLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (deltaMinor == 0L) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.heightIn(min = 36.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun parseSignedMinorOrNull(raw: String): Long? {
    val cleaned = raw.replace(",", "").replace(" ", "").trim()
    if (cleaned.isEmpty() || cleaned == "-" || cleaned == "+" || cleaned == ".") return null
    val evaluated = ExpressionEvaluator.evaluateToMinorOrNull(cleaned)
    if (evaluated != null) return evaluated
    return runCatching {
        BigDecimal(cleaned)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }.getOrNull()
}

internal fun parsePositiveMinorOrNull(raw: String): Long? {
    val cleaned = raw.replace(",", "").replace(" ", "").trim()
    if (cleaned.isEmpty()) return null
    val value = ExpressionEvaluator.evaluateToMinorOrNull(cleaned) ?: return null
    return value.takeIf { it >= 0L }
}

internal fun parseHexColorOrDefault(hex: String, fallback: Color): Color {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLongOrNull(16) ?: return fallback
    return when (clean.length) {
        6 -> Color((0xFF000000L or value).toInt())
        8 -> Color(value.toInt())
        else -> fallback
    }
}

internal fun formatOrdinalDay(day: Int): String {
    val clamped = day.coerceIn(1, 31)
    val mod100 = clamped % 100
    val suffix = if (mod100 in 11..13) {
        "th"
    } else {
        when (clamped % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
    return "$clamped$suffix"
}
