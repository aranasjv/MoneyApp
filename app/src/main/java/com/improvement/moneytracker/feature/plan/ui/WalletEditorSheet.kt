package com.improvement.moneytracker.feature.plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors

private val WalletAccentSwatches = listOf(
    "#006C51",
    "#007DFE",
    "#00B14F",
    "#0D9488",
    "#B91C1C",
    "#7C3AED",
    "#D97706",
    "#64748B"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletEditorSheet(
    initialWallet: WalletModel?,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    onSave: (WalletModel) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditing = initialWallet != null && initialWallet.id > 0L
    val finance = MaterialTheme.financeColors

    var selectedTypeName by rememberSaveable(initialWallet?.id) {
        mutableStateOf((initialWallet?.type ?: WalletType.E_WALLET).name)
    }
    val selectedType = runCatching { WalletType.valueOf(selectedTypeName) }
        .getOrDefault(WalletType.E_WALLET)

    var nameText by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.name.orEmpty())
    }
    var balanceText by rememberSaveable(initialWallet?.id) {
        mutableStateOf(
            initialWallet?.let {
                val sign = if (it.initialBalanceMinor < 0L) "-" else ""
                sign + ExpressionEvaluator.formatMinorAsInput(it.initialBalanceMinor)
            } ?: "0"
        )
    }
    var creditLimitText by rememberSaveable(initialWallet?.id) {
        mutableStateOf(
            initialWallet?.creditLimitMinor?.let { ExpressionEvaluator.formatMinorAsInput(it) } ?: ""
        )
    }
    var dueDayText by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.dueDay?.toString() ?: "25")
    }
    var statementDayText by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.statementDay?.toString() ?: "10")
    }
    var includeInSafeToSpend by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.includeInSafeToSpend ?: (selectedType != WalletType.CREDIT_CARD && selectedType != WalletType.SAVINGS_VAULT))
    }
    var includeInNetWorth by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.includeInNetWorth ?: true)
    }
    var selectedColorHex by rememberSaveable(initialWallet?.id) {
        mutableStateOf(initialWallet?.colorHex ?: WalletAccentSwatches.first())
    }

    val parsedBalanceMinor = remember(balanceText) {
        parseSignedMinorOrNull(balanceText)
    }
    val parsedCreditLimitMinor = remember(creditLimitText) {
        if (creditLimitText.isBlank()) null else parsePositiveMinorOrNull(creditLimitText)
    }
    val parsedDueDay = remember(dueDayText) {
        dueDayText.toIntOrNull()?.coerceIn(1, 31)
    }
    val parsedStatementDay = remember(statementDayText) {
        statementDayText.toIntOrNull()?.coerceIn(1, 31)
    }

    val canSave = nameText.trim().isNotEmpty() && parsedBalanceMinor != null

    MoneyModalBottomSheet(
        title = if (isEditing) "Edit Wallet" else "Add Wallet",
        subtitle = selectedType.label,
        onDismiss = onDismiss,
        modifier = modifier,
        headerTrailing = if (isEditing && onDelete != null) {
            {
                MoneyHeaderIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete wallet",
                    containerColor = finance.expenseRed.copy(alpha = 0.14f),
                    contentColor = finance.expenseRed,
                    onClick = {
                        onDelete(initialWallet!!.id)
                        onDismiss()
                    }
                )
            }
        } else null,
        footer = {
            MoneyPrimaryButton(
                onClick = {
                    val balanceMinor = parsedBalanceMinor ?: 0L
                    val isCard = selectedType == WalletType.CREDIT_CARD
                    val model = (initialWallet ?: WalletModel(name = "")).copy(
                        name = nameText.trim(),
                        type = selectedType,
                        currencyCode = currencyCode,
                        initialBalanceMinor = balanceMinor,
                        creditLimitMinor = if (isCard) parsedCreditLimitMinor else null,
                        statementDay = if (isCard) parsedStatementDay else null,
                        dueDay = if (isCard) parsedDueDay else null,
                        includeInSafeToSpend = includeInSafeToSpend,
                        includeInNetWorth = includeInNetWorth,
                        colorHex = selectedColorHex,
                        iconKey = when (selectedType) {
                            WalletType.CASH -> "payments"
                            WalletType.E_WALLET -> "account_balance_wallet"
                            WalletType.BANK -> "account_balance"
                            WalletType.CREDIT_CARD -> "credit_card"
                            WalletType.SAVINGS_VAULT -> "savings"
                        }
                    )
                    onSave(model)
                    onDismiss()
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isEditing) "Save Wallet" else "Create Wallet",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        SectionMicroHeader(title = "Wallet Type")

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WalletType.entries.forEach { type ->
                MoneyFilterPill(
                    label = type.label,
                    selected = selectedType == type,
                    onClick = {
                        selectedTypeName = type.name
                        if (!isEditing) {
                            includeInSafeToSpend =
                                type != WalletType.CREDIT_CARD && type != WalletType.SAVINGS_VAULT
                        }
                    }
                )
            }
        }

        OutlinedTextField(
            value = nameText,
            onValueChange = { nameText = it },
            label = { Text("Wallet Name") },
            placeholder = { Text("e.g. GCash, BPI Payroll, Cash") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it },
            label = {
                Text(
                    if (isEditing) {
                        "Starting Balance (${CurrencyFormatter.symbolFor(currencyCode)})"
                    } else {
                        "Balance (${CurrencyFormatter.symbolFor(currencyCode)})"
                    }
                )
            },
            supportingText = if (selectedType == WalletType.CREDIT_CARD) {
                { Text("Enter negative amount if card currently has balance owed (e.g. -5000).") }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        if (selectedType == WalletType.CREDIT_CARD) {
            SectionMicroHeader(title = "Credit Card Terms")
            OutlinedTextField(
                value = creditLimitText,
                onValueChange = { creditLimitText = it },
                label = { Text("Credit Limit (${CurrencyFormatter.symbolFor(currencyCode)})") },
                placeholder = { Text("e.g. 60000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = statementDayText,
                    onValueChange = { statementDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Statement Day (1-31)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Due Day (1-31)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionMicroHeader(title = "Accent Color")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WalletAccentSwatches.forEach { hex ->
                val color = parseHexColorOrDefault(hex, MaterialTheme.colorScheme.primary)
                val selected = selectedColorHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(
                            if (selected) {
                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { selectedColorHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected color",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        SectionMicroHeader(title = "Tracking Rules")

        WalletSwitchRow(
            title = "Include in Safe-to-Spend",
            subtitle = "Count this wallet toward your daily spending allowance",
            checked = includeInSafeToSpend,
            onCheckedChange = { includeInSafeToSpend = it }
        )

        WalletSwitchRow(
            title = "Include in Net Worth",
            subtitle = "Include balance in total assets and liabilities",
            checked = includeInNetWorth,
            onCheckedChange = { includeInNetWorth = it }
        )
    }
}

@Composable
private fun WalletSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MoneyTokens.MinTouchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
