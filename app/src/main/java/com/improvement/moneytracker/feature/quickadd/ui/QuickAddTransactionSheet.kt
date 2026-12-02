package com.improvement.moneytracker.feature.quickadd.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.catalog.PhQuickTemplate
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun QuickAddTransactionSheet(
    prefill: QuickAddPrefill = QuickAddPrefill(),
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit = {},
    onOpenReceiptScan: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: QuickAddViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(prefill) {
        viewModel.initWithPrefill(prefill)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is QuickAddEffect.Saved -> {
                    onSaved(effect.message)
                    onDismiss()
                }
                is QuickAddEffect.Error -> Unit
            }
        }
    }

    QuickAddTransactionContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onOpenReceiptScan = onOpenReceiptScan,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@VisibleForTesting
@Composable
internal fun QuickAddTransactionContent(
    uiState: QuickAddUiState,
    onEvent: (QuickAddUiEvent) -> Unit,
    onDismiss: () -> Unit,
    onOpenReceiptScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val success = uiState as? QuickAddUiState.Success
    val title = when {
        success?.isEditing == true -> "Edit Transaction"
        success?.billId != null -> "Pay Bill"
        success?.type == TransactionType.TRANSFER -> "Transfer / Pay Card"
        else -> "Quick Add"
    }
    val subtitle = success?.let { formatQuickAddDate(it.epochDay) }

    MoneyModalBottomSheet(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        modifier = modifier,
        headerTrailing = if (success?.isEditing != true) {
            {
                MoneyFilterPill(
                    label = "Scan",
                    selected = false,
                    leadingIcon = Icons.Rounded.CameraAlt,
                    onClick = onOpenReceiptScan
                )
            }
        } else {
            null
        },
        footer = if (success != null) {
            {
                MoneyPrimaryButton(
                    onClick = { onEvent(QuickAddUiEvent.Save) },
                    enabled = !success.isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            success.isSaving -> "Saving..."
                            success.isEditing -> "Update Transaction"
                            else -> "Save Transaction"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            null
        }
    ) {
        when (uiState) {
            QuickAddUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is QuickAddUiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't open Quick Add",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(QuickAddUiEvent.Retry) }
                )
            }

            is QuickAddUiState.Success -> {
                QuickAddSuccessBody(
                    state = uiState,
                    onEvent = onEvent
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddSuccessBody(
    state: QuickAddUiState.Success,
    onEvent: (QuickAddUiEvent) -> Unit
) {
    val typeOptions = listOf(
        TransactionType.EXPENSE,
        TransactionType.INCOME,
        TransactionType.TRANSFER,
        TransactionType.REFUND
    )
    val selectedTypeIdx = typeOptions.indexOf(state.type).let { if (it >= 0) it else 0 }

    MoneySegmentedControl(
        options = typeOptions.map { it.label },
        selectedIndex = selectedTypeIdx,
        onSelect = { idx -> onEvent(QuickAddUiEvent.SelectType(typeOptions[idx])) }
    )

    if (!state.isEditing) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionMicroHeader(title = "PH Quick Repeat")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.quickTemplates, key = { it.id }) { template ->
                    QuickTemplatePill(
                        template = template,
                        currencyCode = state.currencyCode,
                        onClick = { onEvent(QuickAddUiEvent.ApplyQuickTemplate(template)) }
                    )
                }
            }
        }
    }

    AmountReadoutCard(state = state)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(5_000L to "+50", 10_000L to "+100", 20_000L to "+200", 50_000L to "+500").forEach { (delta, label) ->
            MoneyFilterPill(
                label = label,
                selected = false,
                onClick = { onEvent(QuickAddUiEvent.QuickIncrement(delta)) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    NumericExpressionKeypad(
        activeOperator = state.activeOperator,
        onKey = { key -> onEvent(QuickAddUiEvent.KeypadKey(key)) }
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionMicroHeader(
            title = if (state.type == TransactionType.TRANSFER) "From Wallet" else "Wallet"
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.wallets, key = { it.wallet.id }) { item ->
                MoneyFilterPill(
                    label = item.wallet.name,
                    selected = item.wallet.id == state.selectedWalletId,
                    onClick = { onEvent(QuickAddUiEvent.SelectWallet(item.wallet.id)) }
                )
            }
        }
    }

    if (state.type == TransactionType.TRANSFER) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionMicroHeader(title = "To Wallet")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    items = state.wallets.filter { it.wallet.id != state.selectedWalletId },
                    key = { "to_${it.wallet.id}" }
                ) { item ->
                    MoneyFilterPill(
                        label = item.wallet.name,
                        selected = item.wallet.id == state.selectedToWalletId,
                        onClick = { onEvent(QuickAddUiEvent.SelectToWallet(item.wallet.id)) }
                    )
                }
            }
        }
    }

    val matchingCategories = categoriesForType(state.categories, state.type)
    if (matchingCategories.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionMicroHeader(
                    title = if (state.isSplit7030Enabled) "Primary Category (70%)" else "Category",
                    modifier = Modifier.weight(1f)
                )
                if (state.type == TransactionType.EXPENSE && matchingCategories.size >= 2) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.CallSplit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Split 70/30",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = state.isSplit7030Enabled,
                            onCheckedChange = { onEvent(QuickAddUiEvent.ToggleSplit7030(it)) }
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                matchingCategories.forEach { category ->
                    MoneyFilterPill(
                        label = category.name,
                        selected = category.id == state.selectedCategoryId,
                        onClick = { onEvent(QuickAddUiEvent.SelectCategory(category.id)) }
                    )
                }
            }

            AnimatedVisibility(visible = state.isSplit7030Enabled && state.type == TransactionType.EXPENSE) {
                val primaryMinor = (state.evaluatedAmountMinor * 70L) / 100L
                val secondaryMinor = state.evaluatedAmountMinor - primaryMinor
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SectionMicroHeader(
                        title = "Secondary Category (30%)",
                        trailingText = "${CurrencyFormatter.formatMoney(primaryMinor, state.currencyCode)} / ${CurrencyFormatter.formatMoney(secondaryMinor, state.currencyCode)}"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matchingCategories
                            .filter { it.id != state.selectedCategoryId }
                            .forEach { category ->
                                MoneyFilterPill(
                                    label = category.name,
                                    selected = category.id == state.secondaryCategoryId,
                                    onClick = { onEvent(QuickAddUiEvent.SelectSecondaryCategory(category.id)) }
                                )
                            }
                    }
                }
            }
        }
    }

    if (state.tags.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionMicroHeader(title = "Tags")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.tags.forEach { tag ->
                    MoneyFilterPill(
                        label = tag.name,
                        selected = tag.id in state.selectedTagIds,
                        onClick = { onEvent(QuickAddUiEvent.ToggleTag(tag.id)) }
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = state.merchant,
            onValueChange = { onEvent(QuickAddUiEvent.UpdateMerchant(it)) },
            label = { Text("Merchant / Title") },
            singleLine = true,
            shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = "Previous day",
                onClick = { onEvent(QuickAddUiEvent.SelectDate(state.epochDay - 1L)) }
            )
            Surface(
                shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = shortDateBadge(state.epochDay),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = "Next day",
                onClick = { onEvent(QuickAddUiEvent.SelectDate(state.epochDay + 1L)) }
            )
        }
    }

    OutlinedTextField(
        value = state.note,
        onValueChange = { onEvent(QuickAddUiEvent.UpdateNote(it)) },
        label = { Text("Note (optional)") },
        maxLines = 2,
        shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AmountReadoutCard(state: QuickAddUiState.Success) {
    val finance = MaterialTheme.financeColors
    val typeColor = when (state.type) {
        TransactionType.INCOME,
        TransactionType.REFUND -> finance.incomeGreen
        TransactionType.TRANSFER -> finance.transferBlue
        TransactionType.EXPENSE,
        TransactionType.ADJUSTMENT -> MaterialTheme.colorScheme.onSurface
    }
    val symbol = CurrencyFormatter.symbolFor(state.currencyCode)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (state.validationError != null) finance.expenseRed else finance.cardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.type.label.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = typeColor
                )
                if (state.hasActiveOperator) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "=",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        RichCurrencyText(
                            amountMinor = state.evaluatedAmountMinor,
                            currencyCode = state.currencyCode,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.expression.isBlank()) {
                RichCurrencyText(
                    amountMinor = 0L,
                    currencyCode = state.currencyCode,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = "$symbol${state.expression}",
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = typeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!state.validationError.isNullOrBlank()) {
                Text(
                    text = state.validationError,
                    style = MaterialTheme.typography.labelSmall,
                    color = finance.expenseRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun NumericExpressionKeypad(
    activeOperator: Char?,
    onKey: (String) -> Unit
) {
    val rows = listOf(
        listOf("7", "8", "9", "+"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "BACKSPACE"),
        listOf(".", "0", "00", "CLEAR")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowKeys.forEach { key ->
                    val isOperator = key == "+" || key == "-"
                    val isOperatorActive = isOperator && activeOperator == key.single()
                    val isUtility = key == "BACKSPACE" || key == "CLEAR"

                    val containerColor = when {
                        isOperatorActive -> MaterialTheme.colorScheme.primary
                        isOperator -> MaterialTheme.colorScheme.primaryContainer
                        isUtility -> MaterialTheme.colorScheme.surfaceContainerHighest
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val contentColor = when {
                        isOperatorActive -> MaterialTheme.colorScheme.onPrimary
                        isOperator -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        onClick = { onKey(key) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(38.dp),
                        shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
                        color = containerColor,
                        contentColor = contentColor
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (key == "BACKSPACE") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Backspace",
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = if (key == "CLEAR") "C" else key,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTemplatePill(
    template: PhQuickTemplate,
    currencyCode: String,
    onClick: () -> Unit
) {
    MoneyFilterPill(
        label = "${template.title} • ${CurrencyFormatter.formatCompactMoney(template.amountMinor, currencyCode)}",
        selected = false,
        leadingIcon = iconForTemplate(template.iconKey),
        onClick = onClick
    )
}

private fun iconForTemplate(iconKey: String): ImageVector = when (iconKey) {
    "local_cafe" -> Icons.Rounded.LocalCafe
    "directions_car" -> Icons.Rounded.DirectionsCar
    "wifi" -> Icons.Rounded.Wifi
    "shopping_cart" -> Icons.Rounded.ShoppingCart
    else -> Icons.Rounded.Bolt
}

private fun categoriesForType(
    categories: List<CategoryModel>,
    type: TransactionType
): List<CategoryModel> = when (type) {
    TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
    TransactionType.EXPENSE,
    TransactionType.REFUND -> categories.filter { it.type == CategoryType.EXPENSE }
    TransactionType.TRANSFER,
    TransactionType.ADJUSTMENT -> emptyList()
}

private fun shortDateBadge(epochDay: Long): String {
    val today = CalendarUtils.todayEpochDay()
    return when (epochDay) {
        today -> "Today"
        today - 1L -> "Yesterday"
        else -> LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMM d"))
    }
}

private fun formatQuickAddDate(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val today = CalendarUtils.todayEpochDay()
    val prefix = when (epochDay) {
        today -> "Today • "
        today - 1L -> "Yesterday • "
        else -> ""
    }
    return prefix + date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
}
