package com.improvement.moneytracker.feature.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.improvement.moneytracker.core.designsystem.LocalReceiptPhoto
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailSheet(
    item: TransactionItemUi,
    categoriesById: Map<Long, CategoryModel>,
    currencyCode: String,
    masked: Boolean,
    onDismiss: () -> Unit,
    onEdit: (TransactionModel) -> Unit,
    onDelete: (TransactionModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val tx = item.transaction
    val finance = MaterialTheme.financeColors
    val amountColor = transactionAmountColor(tx.type)
    val explicitSign = transactionExplicitSign(tx)
    val dateLabel = formatDetailDateTime(tx.epochDay, tx.timestampMillis)

    MoneyModalBottomSheet(
        title = item.title,
        subtitle = dateLabel,
        onDismiss = onDismiss,
        modifier = modifier,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneySecondaryTonalButton(
                    onClick = { onDelete(tx) },
                    containerColor = finance.expenseRed.copy(alpha = 0.14f),
                    contentColor = finance.expenseRed,
                    height = MoneyTokens.PrimaryCtaHeight,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                MoneyPrimaryButton(
                    onClick = { onEdit(tx) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) {
        val badgeColor = parseColorHex(item.categoryColorHex, MaterialTheme.colorScheme.primary)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = moneyCategoryIcon(item.categoryIconKey),
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = tx.type.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = amountColor
                        )
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                RichCurrencyText(
                    amountMinor = kotlin.math.abs(tx.amountMinor),
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.headlineSmall,
                    color = amountColor,
                    fontWeight = FontWeight.Bold,
                    explicitSign = explicitSign,
                    masked = masked
                )
            }
        }

        GroupedCardContainer {
            DetailMetaRow(
                label = if (tx.type == TransactionType.TRANSFER) "From Wallet" else "Wallet",
                value = item.walletName
            )
            if (tx.type == TransactionType.TRANSFER && !item.toWalletName.isNullOrBlank()) {
                GroupedCardDivider()
                DetailMetaRow(label = "To Wallet", value = item.toWalletName)
            }
            if (tx.splits.isEmpty() && tx.type != TransactionType.TRANSFER) {
                GroupedCardDivider()
                DetailMetaRow(label = "Category", value = item.categoryName)
            }
            if (!tx.receiptPhotoPath.isNullOrBlank()) {
                GroupedCardDivider()
                DetailMetaRow(label = "Receipt", value = "Photo attached")
            }
            if (tx.notes.isNotBlank()) {
                GroupedCardDivider()
                DetailMetaRow(label = "Note", value = tx.notes)
            }
        }

        if (!tx.receiptPhotoPath.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionMicroHeader(title = "Receipt Photo")
                LocalReceiptPhoto(
                    photoPath = tx.receiptPhotoPath,
                    contentDescription = "Receipt photo for ${item.title}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            }
        }

        if (tx.splits.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionMicroHeader(title = "Category Splits")
                GroupedCardContainer {
                    tx.splits.forEachIndexed { index, split ->
                        if (index > 0) GroupedCardDivider()
                        val splitCat = categoriesById[split.categoryId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = splitCat?.name ?: "Category",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (split.memo.isNotBlank()) {
                                    Text(
                                        text = split.memo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            RichCurrencyText(
                                amountMinor = split.amountMinor,
                                currencyCode = currencyCode,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                masked = masked
                            )
                        }
                    }
                }
            }
        }

        if (tx.tags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionMicroHeader(title = "Tags")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tx.tags.forEach { tag ->
                        MoneyFilterPill(
                            label = "#${tag.name}",
                            selected = true,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Shared compact grouped transaction row used inside [GroupedCardContainer] on Home & Ledger.
 */
@Composable
fun TransactionGroupedRow(
    item: TransactionItemUi,
    currencyCode: String,
    masked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tx = item.transaction
    val badgeColor = parseColorHex(item.categoryColorHex, MaterialTheme.colorScheme.primary)
    val amountColor = transactionAmountColor(tx.type)
    val explicitSign = transactionExplicitSign(tx)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(badgeColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = moneyCategoryIcon(item.categoryIconKey),
                contentDescription = item.categoryName,
                tint = badgeColor,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            RichCurrencyText(
                amountMinor = kotlin.math.abs(tx.amountMinor),
                currencyCode = currencyCode,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                fontWeight = FontWeight.Bold,
                color = amountColor,
                explicitSign = explicitSign,
                masked = masked
            )
            if (tx.tags.isNotEmpty()) {
                Text(
                    text = tx.tags.joinToString(" ") { "#${it.name}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun transactionAmountColor(type: TransactionType): Color {
    val finance = MaterialTheme.financeColors
    return when (type) {
        TransactionType.INCOME,
        TransactionType.REFUND -> finance.incomeGreen
        TransactionType.TRANSFER -> finance.transferBlue
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.ADJUSTMENT -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

private fun transactionExplicitSign(tx: TransactionModel): String? = when (tx.type) {
    TransactionType.INCOME,
    TransactionType.REFUND -> "+"
    TransactionType.EXPENSE -> "-"
    TransactionType.TRANSFER -> null
    TransactionType.ADJUSTMENT -> if (tx.amountMinor >= 0L) "+" else "-"
}

fun parseColorHex(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}

fun moneyCategoryIcon(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "restaurant" -> Icons.Rounded.Restaurant
    "shopping_cart" -> Icons.Rounded.ShoppingCart
    "directions_car" -> Icons.Rounded.DirectionsCar
    "bolt" -> Icons.Rounded.Bolt
    "wifi" -> Icons.Rounded.Wifi
    "medical_services" -> Icons.Rounded.MedicalServices
    "local_cafe" -> Icons.Rounded.LocalCafe
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "savings" -> Icons.Rounded.Savings
    "work" -> Icons.Rounded.Work
    "laptop_mac" -> Icons.Rounded.LaptopMac
    "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
    "swap_horiz" -> Icons.Rounded.SwapHoriz
    "replay" -> Icons.Rounded.Replay
    "tune" -> Icons.Rounded.Tune
    "payments" -> Icons.Rounded.Payments
    "account_balance" -> Icons.Rounded.AccountBalance
    "account_balance_wallet", "wallet" -> Icons.Rounded.AccountBalanceWallet
    "credit_card" -> Icons.Rounded.CreditCard
    "receipt" -> Icons.AutoMirrored.Rounded.ReceiptLong
    else -> Icons.Rounded.Category
}

private fun formatDetailDateTime(epochDay: Long, timestampMillis: Long): String {
    val date = LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
    val time = Instant.ofEpochMilli(timestampMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(DateTimeFormatter.ofPattern("h:mm a"))
    return "$date • $time"
}
