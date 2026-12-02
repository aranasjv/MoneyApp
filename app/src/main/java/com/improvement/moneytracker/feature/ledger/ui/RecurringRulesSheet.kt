package com.improvement.moneytracker.feature.ledger.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyCard
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun RecurringRulesSheet(
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: RecurringRulesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RecurringRulesEffect.ShowMessage -> onShowMessage(effect.message)
            }
        }
    }

    RecurringRulesContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onDismiss = onDismiss,
        modifier = modifier
    )
}

@VisibleForTesting
@Composable
internal fun RecurringRulesContent(
    uiState: RecurringRulesUiState,
    onEvent: (RecurringRulesUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val success = uiState as? RecurringRulesUiState.Success

    MoneyModalBottomSheet(
        title = "Recurring Rules",
        subtitle = success?.let { "${it.rules.count { r -> r.isActive }} active • ${it.pendingTransactions.size} pending" },
        onDismiss = onDismiss,
        modifier = modifier,
        headerTrailing = if (success != null) {
            {
                MoneyFilterPill(
                    label = if (success.form.isOpen) "Close" else "Add Rule",
                    selected = success.form.isOpen,
                    leadingIcon = if (success.form.isOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                    onClick = { onEvent(RecurringRulesUiEvent.ToggleAddForm) }
                )
            }
        } else {
            null
        },
        footer = if (success != null) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoneySecondaryTonalButton(
                        onClick = { onEvent(RecurringRulesUiEvent.RunDueRulesNow) },
                        enabled = !success.isRunningDueCheck,
                        height = MoneyTokens.PrimaryCtaHeight,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (success.isRunningDueCheck) "Checking..." else "Run Due",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    MoneyPrimaryButton(
                        onClick = if (success.form.isOpen) {
                            { onEvent(RecurringRulesUiEvent.SaveRule) }
                        } else {
                            onDismiss
                        },
                        enabled = !success.form.isSaving,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (success.form.isOpen) {
                                if (success.form.isSaving) "Saving..." else "Save Rule"
                            } else {
                                "Done"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            null
        }
    ) {
        when (uiState) {
            RecurringRulesUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is RecurringRulesUiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't load recurring rules",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(RecurringRulesUiEvent.Retry) }
                )
            }

            is RecurringRulesUiState.Success -> {
                RecurringRulesSuccessBody(
                    state = uiState,
                    onEvent = onEvent
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringRulesSuccessBody(
    state: RecurringRulesUiState.Success,
    onEvent: (RecurringRulesUiEvent) -> Unit
) {
    val finance = MaterialTheme.financeColors

    AnimatedVisibility(visible = state.form.isOpen) {
        AddRecurringRuleForm(
            form = state.form,
            currencyCode = state.currencyCode,
            wallets = state.wallets,
            categories = state.categories,
            onEvent = onEvent
        )
    }

    if (state.pendingTransactions.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionMicroHeader(
                title = "Pending Approvals",
                trailingText = "${state.pendingTransactions.size} awaiting"
            )
            GroupedCardContainer {
                state.pendingTransactions.forEachIndexed { idx, item ->
                    if (idx > 0) GroupedCardDivider()
                    val tx = item.transaction
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.subtitle} • ${formatEpochDate(tx.epochDay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        RichCurrencyText(
                            amountMinor = tx.amountMinor,
                            currencyCode = state.currencyCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (tx.type == TransactionType.INCOME) finance.incomeGreen else MaterialTheme.colorScheme.onSurface,
                            masked = false
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoneyFilterPill(
                            label = "Approve",
                            selected = true,
                            leadingIcon = Icons.Rounded.Check,
                            onClick = { onEvent(RecurringRulesUiEvent.ApprovePending(tx.id)) }
                        )
                        MoneyFilterPill(
                            label = "Skip",
                            selected = false,
                            leadingIcon = Icons.Rounded.Close,
                            onClick = { onEvent(RecurringRulesUiEvent.SkipPending(tx.id)) }
                        )
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionMicroHeader(
            title = "Scheduled Rules",
            trailingText = "${state.rules.size} total"
        )

        if (state.rules.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Repeat,
                title = "No recurring rules yet",
                subtitle = "Automate payroll deposits, rent, or subscriptions with auto-post or approval prompts.",
                actionLabel = "Add First Rule",
                onAction = { onEvent(RecurringRulesUiEvent.ToggleAddForm) }
            )
        } else {
            GroupedCardContainer {
                state.rules.forEachIndexed { idx, rule ->
                    if (idx > 0) GroupedCardDivider()
                    val walletName = state.walletsById[rule.walletId]?.wallet?.name ?: "Wallet"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = rule.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${rule.frequency.label} • $walletName • Next ${formatEpochDate(rule.nextRunEpochDay)}" +
                                    if (rule.autoPost) "" else " • Approval",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            RichCurrencyText(
                                amountMinor = rule.amountMinor,
                                currencyCode = state.currencyCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (rule.type == TransactionType.INCOME) {
                                    finance.incomeGreen
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                explicitSign = if (rule.type == TransactionType.INCOME) "+" else null,
                                masked = false
                            )
                        }

                        Switch(
                            checked = rule.isActive,
                            onCheckedChange = { checked ->
                                onEvent(RecurringRulesUiEvent.ToggleRuleActive(rule.id, checked))
                            }
                        )

                        MoneyHeaderIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${rule.title}",
                            onClick = { onEvent(RecurringRulesUiEvent.DeleteRule(rule.id)) },
                            containerColor = finance.expenseRed.copy(alpha = 0.12f),
                            contentColor = finance.expenseRed
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRecurringRuleForm(
    form: RecurringRuleFormDraft,
    currencyCode: String,
    wallets: List<com.improvement.moneytracker.domain.WalletWithBalance>,
    categories: List<com.improvement.moneytracker.core.model.CategoryModel>,
    onEvent: (RecurringRulesUiEvent) -> Unit
) {
    val finance = MaterialTheme.financeColors
    val typeOptions = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
    val selectedTypeIdx = typeOptions.indexOf(form.type).let { if (it >= 0) it else 0 }

    MoneyCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionMicroHeader(title = "New Recurring Rule")

            MoneySegmentedControl(
                options = typeOptions.map { it.label },
                selectedIndex = selectedTypeIdx,
                onSelect = { idx -> onEvent(RecurringRulesUiEvent.SelectType(typeOptions[idx])) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = form.title,
                    onValueChange = { onEvent(RecurringRulesUiEvent.UpdateTitle(it)) },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = form.amountText,
                    onValueChange = { onEvent(RecurringRulesUiEvent.UpdateAmountText(it)) },
                    label = { Text("Amount (${CurrencyFormatter.symbolFor(currencyCode)})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
                    modifier = Modifier.weight(0.75f)
                )
            }

            SectionMicroHeader(title = "Frequency")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecurringFrequency.entries.forEach { freq ->
                    MoneyFilterPill(
                        label = freq.label,
                        selected = form.frequency == freq,
                        onClick = { onEvent(RecurringRulesUiEvent.SelectFrequency(freq)) }
                    )
                }
            }

            SectionMicroHeader(title = if (form.type == TransactionType.TRANSFER) "From Wallet" else "Wallet")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wallets, key = { "rule_w_${it.wallet.id}" }) { item ->
                    MoneyFilterPill(
                        label = item.wallet.name,
                        selected = item.wallet.id == form.walletId,
                        onClick = { onEvent(RecurringRulesUiEvent.SelectWallet(item.wallet.id)) }
                    )
                }
            }

            if (form.type == TransactionType.TRANSFER) {
                SectionMicroHeader(title = "To Wallet")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = wallets.filter { it.wallet.id != form.walletId },
                        key = { "rule_to_${it.wallet.id}" }
                    ) { item ->
                        MoneyFilterPill(
                            label = item.wallet.name,
                            selected = item.wallet.id == form.toWalletId,
                            onClick = { onEvent(RecurringRulesUiEvent.SelectToWallet(item.wallet.id)) }
                        )
                    }
                }
            } else {
                val matchingCats = when (form.type) {
                    TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
                    else -> categories.filter { it.type == CategoryType.EXPENSE }
                }
                if (matchingCats.isNotEmpty()) {
                    SectionMicroHeader(title = "Category")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(matchingCats, key = { "rule_cat_${it.id}" }) { cat ->
                            MoneyFilterPill(
                                label = cat.name,
                                selected = cat.id == form.categoryId,
                                onClick = { onEvent(RecurringRulesUiEvent.SelectCategory(cat.id)) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-post entries",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (form.autoPost) "Posts directly on due day" else "Creates pending approval first",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = form.autoPost,
                    onCheckedChange = { onEvent(RecurringRulesUiEvent.ToggleAutoPost(it)) }
                )
            }

            if (!form.validationError.isNullOrBlank()) {
                Text(
                    text = form.validationError,
                    style = MaterialTheme.typography.labelSmall,
                    color = finance.expenseRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun formatEpochDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMM d"))
