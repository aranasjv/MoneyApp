package com.improvement.moneytracker.feature.ledger.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.feature.quickadd.ui.QuickAddPrefill
import com.improvement.moneytracker.feature.quickadd.ui.toQuickAddPrefill
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyCard
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors

@Composable
fun LedgerRoute(
    onOpenQuickAdd: (QuickAddPrefill) -> Unit,
    onShowMessage: (message: String, undoTransactionId: Long?) -> Unit = { _, _ -> },
    onOpenRecurringRules: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LedgerEffect.ShowMessage -> onShowMessage(effect.message, effect.undoTransactionId)
                is LedgerEffect.OpenEdit -> onOpenQuickAdd(effect.transaction.toQuickAddPrefill())
                LedgerEffect.OpenAdd -> onOpenQuickAdd(QuickAddPrefill(type = TransactionType.EXPENSE))
                LedgerEffect.OpenRecurringRules -> onOpenRecurringRules()
            }
        }
    }

    LedgerScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        contentPadding = contentPadding,
        modifier = modifier
    )
}

@VisibleForTesting
@Composable
internal fun LedgerScreen(
    uiState: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    when (uiState) {
        LedgerUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is LedgerUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't load ledger",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(LedgerUiEvent.Retry) }
                )
            }
        }

        is LedgerUiState.Success -> {
            LedgerSuccessContent(
                state = uiState,
                onEvent = onEvent,
                contentPadding = contentPadding,
                modifier = modifier
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerSuccessContent(
    state: LedgerUiState.Success,
    onEvent: (LedgerUiEvent) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val bottomClearance = contentPadding.calculateBottomPadding() +
        MoneyTokens.FloatingActionHeight +
        MoneyTokens.FloatingChromeGap +
        20.dp

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ledger_header") {
                LedgerMonthHeader(
                    monthLabel = state.monthLabel,
                    isSearchExpanded = state.isSearchExpanded,
                    onPrevMonth = { onEvent(LedgerUiEvent.PreviousMonth) },
                    onNextMonth = { onEvent(LedgerUiEvent.NextMonth) },
                    onToggleSearch = { onEvent(LedgerUiEvent.ToggleSearch) }
                )
            }

            item(key = "ledger_search") {
                AnimatedVisibility(visible = state.isSearchExpanded) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = { onEvent(LedgerUiEvent.UpdateSearchQuery(it)) },
                        placeholder = { Text("Search merchant, note, category, wallet, tag") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                MoneyHeaderIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    onClick = { onEvent(LedgerUiEvent.UpdateSearchQuery("")) }
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "ledger_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.selectedCategoryId != null && state.selectedCategoryName != null) {
                            item(key = "filter_cat") {
                                MoneyFilterPill(
                                    label = state.selectedCategoryName,
                                    selected = true,
                                    leadingIcon = Icons.Rounded.Close,
                                    onClick = { onEvent(LedgerUiEvent.SelectCategoryFilter(null)) }
                                )
                            }
                        }

                        item(key = "filter_all") {
                            MoneyFilterPill(
                                label = "All",
                                selected = state.selectedTypeFilter == null,
                                onClick = { onEvent(LedgerUiEvent.SelectTypeFilter(null)) }
                            )
                        }

                        items(
                            items = TransactionType.entries,
                            key = { "filter_type_${it.name}" }
                        ) { type ->
                            MoneyFilterPill(
                                label = type.label,
                                selected = state.selectedTypeFilter == type,
                                onClick = { onEvent(LedgerUiEvent.SelectTypeFilter(type)) }
                            )
                        }

                        if (state.availableTags.isNotEmpty()) {
                            item(key = "filter_tags") {
                                val selectedTagName = state.availableTags
                                    .firstOrNull { it.id == state.selectedTagId }?.name
                                MoneyFilterPill(
                                    label = selectedTagName?.let { "#$it" } ?: "Tags",
                                    selected = state.isTagsExpanded || state.selectedTagId != null,
                                    leadingIcon = Icons.Rounded.LocalOffer,
                                    onClick = { onEvent(LedgerUiEvent.ToggleTagsPanel) }
                                )
                            }
                        }

                        item(key = "filter_receipt") {
                            MoneyFilterPill(
                                label = "Has Receipt",
                                selected = state.hasReceiptOnly,
                                leadingIcon = Icons.Rounded.PhotoCamera,
                                onClick = { onEvent(LedgerUiEvent.ToggleHasReceipt) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = state.isTagsExpanded && state.availableTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.availableTags.forEach { tag ->
                                MoneyFilterPill(
                                    label = "#${tag.name}",
                                    selected = state.selectedTagId == tag.id,
                                    onClick = { onEvent(LedgerUiEvent.SelectTagFilter(tag.id)) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "cashflow_strip") {
                MonthlyCashflowStrip(
                    cashflow = state.monthlyCashflow,
                    currencyCode = state.currencyCode,
                    masked = state.privacyMasked
                )
            }

            item(key = "recurring_rules_strip") {
                RecurringRulesSummaryStrip(
                    rulesCount = state.recurringRulesCount,
                    pendingCount = state.pendingRecurringCount,
                    onClick = { onEvent(LedgerUiEvent.OpenRecurringRules) }
                )
            }

            if (state.dayGroups.isEmpty()) {
                item(key = "ledger_empty") {
                    val hasFilters = state.selectedTypeFilter != null ||
                        state.selectedTagId != null ||
                        state.hasReceiptOnly ||
                        state.selectedCategoryId != null ||
                        state.searchQuery.isNotBlank()

                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = if (hasFilters) "No matching transactions" else "No activity in ${state.monthLabel}",
                        subtitle = if (hasFilters) {
                            "Try clearing one of your active filters or search terms."
                        } else {
                            "Record an expense, income, or wallet transfer to build this month's ledger."
                        },
                        actionLabel = if (hasFilters) "Clear Filters" else "Add Transaction",
                        onAction = {
                            if (hasFilters) {
                                onEvent(LedgerUiEvent.ClearAllFilters)
                            } else {
                                onEvent(LedgerUiEvent.OpenAddTransaction)
                            }
                        },
                        secondaryActionLabel = if (hasFilters) "Add Transaction" else null,
                        onSecondaryAction = if (hasFilters) {
                            { onEvent(LedgerUiEvent.OpenAddTransaction) }
                        } else {
                            null
                        }
                    )
                }
            } else {
                items(
                    items = state.dayGroups,
                    key = { "day_${it.epochDay}" }
                ) { group ->
                    val netText = if (group.dailyNetMinor != 0L) {
                        CurrencyFormatter.formatMoney(
                            amountMinor = kotlin.math.abs(group.dailyNetMinor),
                            currencyCode = state.currencyCode,
                            explicitSign = if (group.dailyNetMinor > 0L) "+" else "-",
                            masked = state.privacyMasked
                        )
                    } else {
                        null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionMicroHeader(
                            title = group.headerLabel,
                            trailingText = netText
                        )
                        GroupedCardContainer {
                            group.items.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    GroupedCardDivider(startIndent = 64.dp)
                                }
                                TransactionGroupedRow(
                                    item = item,
                                    currencyCode = state.currencyCode,
                                    masked = state.privacyMasked,
                                    onClick = { onEvent(LedgerUiEvent.InspectTransaction(item)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        state.inspectingTransaction?.let { inspecting ->
            TransactionDetailSheet(
                item = inspecting,
                categoriesById = state.categoriesById,
                currencyCode = state.currencyCode,
                masked = state.privacyMasked,
                onDismiss = { onEvent(LedgerUiEvent.DismissInspect) },
                onEdit = { tx -> onEvent(LedgerUiEvent.EditTransaction(tx)) },
                onDelete = { tx -> onEvent(LedgerUiEvent.DeleteTransaction(tx)) }
            )
        }
    }
}

@Composable
private fun LedgerMonthHeader(
    monthLabel: String,
    isSearchExpanded: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleSearch: () -> Unit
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
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = "Previous month",
                onClick = onPrevMonth
            )
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MoneyHeaderIconButton(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = "Next month",
                onClick = onNextMonth
            )
        }

        MoneyHeaderIconButton(
            icon = if (isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
            contentDescription = if (isSearchExpanded) "Close search" else "Search transactions",
            onClick = onToggleSearch,
            containerColor = if (isSearchExpanded) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isSearchExpanded) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun MonthlyCashflowStrip(
    cashflow: MonthlyCashflowSummary,
    currencyCode: String,
    masked: Boolean
) {
    val finance = MaterialTheme.financeColors
    MoneyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CashflowMetricColumn(
                label = "Inflow",
                amountMinor = cashflow.incomeMinor,
                currencyCode = currencyCode,
                color = finance.incomeGreen,
                masked = masked,
                modifier = Modifier.weight(1f)
            )
            CashflowMetricColumn(
                label = "Outflow",
                amountMinor = cashflow.expenseMinor,
                currencyCode = currencyCode,
                color = finance.expenseRed,
                masked = masked,
                modifier = Modifier.weight(1f)
            )
            CashflowMetricColumn(
                label = "Net",
                amountMinor = kotlin.math.abs(cashflow.netCashflowMinor),
                currencyCode = currencyCode,
                color = if (cashflow.netCashflowMinor >= 0L) finance.incomeGreen else finance.expenseRed,
                explicitSign = if (cashflow.netCashflowMinor > 0L) "+" else if (cashflow.netCashflowMinor < 0L) "-" else null,
                masked = masked,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CashflowMetricColumn(
    label: String,
    amountMinor: Long,
    currencyCode: String,
    color: androidx.compose.ui.graphics.Color,
    masked: Boolean,
    explicitSign: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        RichCurrencyText(
            amountMinor = amountMinor,
            currencyCode = currencyCode,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            explicitSign = explicitSign,
            masked = masked
        )
    }
}

@Composable
private fun RecurringRulesSummaryStrip(
    rulesCount: Int,
    pendingCount: Int,
    onClick: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val hasPending = pendingCount > 0
    val accent = if (hasPending) finance.warningAmber else MaterialTheme.colorScheme.primary
    val label = "$rulesCount recurring rules ($pendingCount pending)"

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = if (hasPending) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasPending) accent.copy(alpha = 0.28f) else finance.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Repeat,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Manage recurring rules",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
