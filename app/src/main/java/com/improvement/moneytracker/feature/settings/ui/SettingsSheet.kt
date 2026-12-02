package com.improvement.moneytracker.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.network.DeepSeekCoachClient
import com.improvement.moneytracker.core.network.GeminiVisionClient
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors

private val SUPPORTED_CURRENCIES = listOf(
    "PHP" to "PHP (₱)",
    "USD" to "USD ($)"
)

private val CYCLE_START_PRESETS = listOf(
    1 to "1st",
    15 to "15th",
    25 to "25th"
)

@Composable
fun SettingsRoute(
    onDismiss: () -> Unit,
    onOpenRecurringRules: () -> Unit = {},
    onShowSnackbar: (String) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCategoriesManager by rememberSaveable { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(SettingsUiEvent.ExportBackup(uri.toString()))
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(SettingsUiEvent.RestoreBackup(uri.toString()))
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(SettingsUiEvent.ExportCsv(uri.toString()))
        }
    }

    val statusMessage = (uiState as? SettingsUiState.Success)?.data?.statusMessage
    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            onShowSnackbar(statusMessage)
            viewModel.onEvent(SettingsUiEvent.ClearMessage)
        }
    }

    MoneyModalBottomSheet(
        title = "Settings",
        subtitle = "Theme, pay cycle, security, BYOK AI & backup",
        onDismiss = onDismiss,
        footer = {
            MoneyPrimaryButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        SettingsSheetContent(
            uiState = uiState,
            onEvent = viewModel::onEvent,
            onOpenCategoriesManager = { showCategoriesManager = true },
            onOpenRecurringRules = onOpenRecurringRules,
            onRequestExportBackup = {
                exportBackupLauncher.launch("moneytracker_backup.json")
            },
            onRequestRestoreBackup = {
                restoreBackupLauncher.launch(arrayOf("application/json", "text/plain"))
            },
            onRequestExportCsv = {
                exportCsvLauncher.launch("moneytracker_transactions.csv")
            }
        )
    }

    if (showCategoriesManager) {
        val successData = (uiState as? SettingsUiState.Success)?.data
        if (successData != null) {
            CategoriesManagerSheet(
                categories = successData.categories,
                onAddCategory = { name, type, group, colorHex ->
                    viewModel.onEvent(SettingsUiEvent.AddCategory(name, type, group, colorHex))
                },
                onSetArchived = { categoryId, archived ->
                    viewModel.onEvent(SettingsUiEvent.SetCategoryArchived(categoryId, archived))
                },
                onDismiss = { showCategoriesManager = false }
            )
        }
    }
}

@VisibleForTesting
@Composable
internal fun SettingsSheetContent(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    onOpenCategoriesManager: () -> Unit,
    onOpenRecurringRules: () -> Unit,
    onRequestExportBackup: () -> Unit,
    onRequestRestoreBackup: () -> Unit,
    onRequestExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (uiState) {
        SettingsUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is SettingsUiState.Error -> {
            EmptyStatePanel(
                icon = Icons.Rounded.ErrorOutline,
                title = "Unable to load settings",
                subtitle = uiState.message,
                actionLabel = "Retry",
                onAction = { onEvent(SettingsUiEvent.Retry) },
                modifier = modifier
            )
        }

        is SettingsUiState.Success -> {
            val data = uiState.data
            var showGeminiKey by rememberSaveable { mutableStateOf(false) }
            var showDeepseekKey by rememberSaveable { mutableStateOf(false) }
            var showPinEditor by rememberSaveable { mutableStateOf(false) }
            var pinDraft by rememberSaveable { mutableStateOf("") }

            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Appearance, Currency & Pay Cycle
                SettingsSectionBlock(title = "Appearance, Currency & Cycle") {
                    MoneySegmentedControl(
                        options = ThemeMode.entries.map { it.label },
                        selectedIndex = ThemeMode.entries.indexOf(data.themeMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            onEvent(SettingsUiEvent.SelectTheme(ThemeMode.entries[idx]))
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SUPPORTED_CURRENCIES, key = { it.first }) { (code, label) ->
                            MoneyFilterPill(
                                label = label,
                                selected = data.currencyCode == code,
                                onClick = { onEvent(SettingsUiEvent.SelectCurrency(code)) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pay-Cycle Mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MoneySegmentedControl(
                        options = PayCycleMode.entries.map { it.label },
                        selectedIndex = PayCycleMode.entries.indexOf(data.payCycleMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            onEvent(SettingsUiEvent.SelectPayCycleMode(PayCycleMode.entries[idx]))
                        }
                    )
                    if (data.payCycleMode == PayCycleMode.MONTHLY) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Budget Cycle Start Day",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CYCLE_START_PRESETS, key = { it.first }) { (day, label) ->
                                MoneyFilterPill(
                                    label = label,
                                    selected = data.budgetCycleStartDay == day,
                                    onClick = { onEvent(SettingsUiEvent.SelectCycleStartDay(day)) }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsSwitchRow(
                        label = "Hide Balances by Default",
                        subtitle = "Mask all currency amounts across Home, Ledger, Plan & Insights",
                        checked = data.hideAmountsPrivacyMode,
                        onCheckedChange = { onEvent(SettingsUiEvent.ToggleHideBalances(it)) }
                    )
                }

                // 2. Active Ledger Slot (Personal / Household)
                SettingsSectionBlock(
                    title = "Ledger Slot",
                    subtitle = "Isolate wallets, transactions, budgets, recurring rules, and goals per ledger."
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(data.ledgerSlots, key = { it.id }) { slot ->
                            MoneyFilterPill(
                                label = slot.label,
                                selected = slot.id == data.activeLedgerId,
                                onClick = { onEvent(SettingsUiEvent.SwitchLedgerSlot(slot.id)) },
                                leadingIcon = Icons.Rounded.Person
                            )
                        }
                    }
                }

                // 3. Categories & Recurring Rules
                SettingsSectionBlock(
                    title = "Categories & Automation",
                    subtitle = "${data.categories.count { !it.isArchived }} active categories • Manage scheduled rules"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoneySecondaryTonalButton(
                            onClick = onOpenCategoriesManager,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Categories",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MoneySecondaryTonalButton(
                            onClick = onOpenRecurringRules,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Recurring Rules",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 4. Security & Privacy (Biometric / PIN App Lock)
                SettingsSectionBlock(
                    title = "Security & Privacy",
                    subtitle = if (data.hasPin) "4-digit PIN configured (encrypted in Keystore)" else "Uses device biometrics / screen lock when enabled"
                ) {
                    SettingsSwitchRow(
                        label = "Biometric / PIN Lock",
                        subtitle = "Require unlock on app launch and when returning from background",
                        checked = data.biometricLockEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ToggleBiometricLock(it)) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoneySecondaryTonalButton(
                            onClick = { showPinEditor = !showPinEditor },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (data.hasPin) "Change 4-Digit PIN" else "Set 4-Digit PIN",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (data.hasPin) {
                            MoneySecondaryTonalButton(
                                onClick = {
                                    onEvent(SettingsUiEvent.ClearPin)
                                    showPinEditor = false
                                    pinDraft = ""
                                }
                            ) {
                                Text(
                                    text = "Clear PIN",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showPinEditor) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pinDraft,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(4)
                                    pinDraft = digits
                                },
                                label = { Text("4-Digit PIN") },
                                placeholder = { Text("••••") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier.fillMaxWidth()
                            )
                            MoneySecondaryTonalButton(
                                onClick = {
                                    onEvent(SettingsUiEvent.SavePin(pinDraft))
                                    if (pinDraft.length == 4) {
                                        pinDraft = ""
                                        showPinEditor = false
                                    }
                                },
                                enabled = pinDraft.length == 4,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Encrypted PIN", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 5. AI Keys (Encrypted BYOK)
                SettingsSectionBlock(
                    title = "AI Keys (Encrypted BYOK)",
                    subtitle = "Keys stay in Android Keystore and are excluded from backups."
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiProvider.entries, key = { it.name }) { provider ->
                            val shortLabel = when (provider) {
                                AiProvider.HYBRID -> "Hybrid"
                                AiProvider.GEMINI -> "Gemini Only"
                                AiProvider.DEEPSEEK -> "DeepSeek Only"
                            }
                            MoneyFilterPill(
                                label = shortLabel,
                                selected = provider == data.aiProvider,
                                onClick = { onEvent(SettingsUiEvent.SelectAiProvider(provider)) },
                                leadingIcon = Icons.Rounded.AutoAwesome
                            )
                        }
                    }

                    if (data.aiProvider == AiProvider.GEMINI || data.aiProvider == AiProvider.HYBRID) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Gemini Vision Key (Receipt Photo Scan)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = data.geminiApiKeyInput,
                            onValueChange = { onEvent(SettingsUiEvent.UpdateGeminiKeyInput(it)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("AIza...") },
                            visualTransformation = if (showGeminiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                    Icon(
                                        imageVector = if (showGeminiKey) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showGeminiKey) "Hide key" else "Show key"
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GeminiVisionClient.SUPPORTED_MODELS) { model ->
                                MoneyFilterPill(
                                    label = model,
                                    selected = data.geminiModel == model,
                                    onClick = { onEvent(SettingsUiEvent.SelectGeminiModel(model)) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MoneySecondaryTonalButton(
                            onClick = { onEvent(SettingsUiEvent.SaveGeminiKey) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Gemini Key", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (data.aiProvider == AiProvider.DEEPSEEK || data.aiProvider == AiProvider.HYBRID) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "DeepSeek Key (AI Finance Coach)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = data.deepseekApiKeyInput,
                            onValueChange = { onEvent(SettingsUiEvent.UpdateDeepseekKeyInput(it)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("DeepSeek API Key") },
                            placeholder = { Text("sk-...") },
                            visualTransformation = if (showDeepseekKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showDeepseekKey = !showDeepseekKey }) {
                                    Icon(
                                        imageVector = if (showDeepseekKey) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (showDeepseekKey) "Hide key" else "Show key"
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DeepSeekCoachClient.SUPPORTED_MODELS) { model ->
                                MoneyFilterPill(
                                    label = model,
                                    selected = data.deepseekModel == model,
                                    onClick = { onEvent(SettingsUiEvent.SelectDeepseekModel(model)) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MoneySecondaryTonalButton(
                            onClick = { onEvent(SettingsUiEvent.SaveDeepseekKey) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save DeepSeek Key", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    MoneySecondaryTonalButton(
                        onClick = { onEvent(SettingsUiEvent.TestAiConnection) },
                        enabled = !data.isTestingConnection,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (data.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Testing Connection...")
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test AI Connection", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!data.connectionTestMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val finance = MaterialTheme.financeColors
                        val tint = when (data.connectionTestSuccess) {
                            true -> finance.incomeGreen
                            false -> finance.expenseRed
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = data.connectionTestMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tint
                        )
                    }
                }

                // 6. Smart Alerts & Reminders
                SettingsSectionBlock(title = "Alerts & Reminders") {
                    SettingsSwitchRow(
                        label = "Bill Due Reminders",
                        subtitle = "Background WorkManager notifications before bills are due",
                        checked = data.billRemindersEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ToggleBillReminders(it)) }
                    )
                    SettingsSwitchRow(
                        label = "Overspend Alerts",
                        subtitle = "Warn when category budgets reach threshold or exceed cap",
                        checked = data.overspendAlertsEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ToggleOverspendAlerts(it)) }
                    )
                    SettingsSwitchRow(
                        label = "Daily Log Nudge",
                        subtitle = "Gentle evening reminder if no activity was logged today",
                        checked = data.dailyLogNudgeEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ToggleDailyLogNudge(it)) }
                    )
                }

                // 7. Data Ownership (SAF JSON Backup/Restore + CSV Export)
                SettingsSectionBlock(
                    title = "Data Ownership (Local SAF)",
                    subtitle = "Export or restore full JSON ledger backups, or export transactions as CSV."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoneySecondaryTonalButton(
                            onClick = onRequestExportBackup,
                            enabled = !data.isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Export JSON",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MoneySecondaryTonalButton(
                            onClick = onRequestRestoreBackup,
                            enabled = !data.isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Restore JSON",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MoneySecondaryTonalButton(
                        onClick = onRequestExportCsv,
                        enabled = !data.isBackupBusy,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TableView,
                            contentDescription = null,
                            modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (data.isBackupBusy) "Working..." else "CSV Export (Transactions)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = label,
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
