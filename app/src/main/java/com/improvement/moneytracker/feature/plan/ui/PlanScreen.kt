package com.improvement.moneytracker.feature.plan.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.SavingsGoalProgress
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.components.CategoryProgressBar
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
import com.improvement.moneytracker.ui.components.SafeToSpendRing
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.components.WalletBrandCard
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PlanRoute(
    contentPadding: PaddingValues = PaddingValues(0.dp),
    initialSegment: PlanSegment? = null,
    onConsumedInitialSegment: () -> Unit = {},
    addRequestToken: Int = 0,
    onSelectedSegmentChanged: (PlanSegment) -> Unit = {},
    onPayCard: (creditCardWalletId: Long, owedMinor: Long) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    modifier: Modifier = Modifier,
    viewModel: PlanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val localSnackbarHostState = remember { SnackbarHostState() }
    val activeSnackbarHostState = snackbarHostState ?: localSnackbarHostState

    LaunchedEffect(initialSegment) {
        if (initialSegment != null) {
            viewModel.selectInitialSegment(initialSegment)
            onConsumedInitialSegment()
        }
    }

    LaunchedEffect(uiState) {
        val success = uiState as? PlanUiState.Success
        if (success != null) {
            onSelectedSegmentChanged(success.selectedSegment)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlanEffect.ShowSnackbar -> activeSnackbarHostState.showSnackbar(effect.message)
                is PlanEffect.NavigateToPayCard -> onPayCard(effect.creditCardWalletId, effect.owedMinor)
                PlanEffect.OpenSettings -> onOpenSettings()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PlanScreen(
            uiState = uiState,
            onEvent = viewModel::onEvent,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
            externalAddRequestToken = addRequestToken
        )

        if (snackbarHostState == null) {
            SnackbarHost(
                hostState = localSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
    }
}

@VisibleForTesting
@Composable
internal fun PlanScreen(
    uiState: PlanUiState,
    onEvent: (PlanUiEvent) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
    externalAddRequestToken: Int = 0
) {
    when (uiState) {
        PlanUiState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Loading financial plan...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is PlanUiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't load plan",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(PlanUiEvent.Retry) }
                )
            }
        }

        is PlanUiState.Success -> {
            PlanSuccessContent(
                state = uiState,
                onEvent = onEvent,
                contentPadding = contentPadding,
                externalAddRequestToken = externalAddRequestToken,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun PlanSuccessContent(
    state: PlanUiState.Success,
    onEvent: (PlanUiEvent) -> Unit,
    contentPadding: PaddingValues,
    externalAddRequestToken: Int,
    modifier: Modifier = Modifier
) {
    var selectedWalletForDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showWalletEditor by rememberSaveable { mutableStateOf(false) }
    var editingWalletId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showPlanEditor by rememberSaveable { mutableStateOf(false) }
    var planEditorMode by rememberSaveable { mutableStateOf(PlanEditorMode.BUDGET_50_30_20) }
    var editingBillId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingGoalId by rememberSaveable { mutableStateOf<Long?>(null) }

    var contributingGoalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var lastHandledToken by rememberSaveable { mutableIntStateOf(externalAddRequestToken) }

    fun openCreateWallet() {
        editingWalletId = null
        showWalletEditor = true
    }

    fun openPlanEditor(mode: PlanEditorMode, bill: BillModel? = null, goal: SavingsGoalModel? = null) {
        planEditorMode = mode
        editingBillId = bill?.id
        editingGoalId = goal?.id
        showPlanEditor = true
    }

    LaunchedEffect(externalAddRequestToken) {
        if (externalAddRequestToken > lastHandledToken) {
            lastHandledToken = externalAddRequestToken
            when (state.selectedSegment) {
                PlanSegment.WALLETS -> openCreateWallet()
                PlanSegment.BUDGETS -> openPlanEditor(PlanEditorMode.BUDGET_50_30_20)
                PlanSegment.GOALS -> openPlanEditor(PlanEditorMode.GOAL)
            }
        }
    }

    val listPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 16.dp
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "plan_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Plan",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (state.selectedSegment) {
                                PlanSegment.WALLETS -> "Net worth, wallets & credit cards"
                                PlanSegment.BUDGETS -> "Monthly caps & upcoming bills"
                                PlanSegment.GOALS -> "Earmarked savings & milestones"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoneyHeaderIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = when (state.selectedSegment) {
                                PlanSegment.WALLETS -> "Add wallet"
                                PlanSegment.BUDGETS -> "Add budget or bill"
                                PlanSegment.GOALS -> "Add savings goal"
                            },
                            onClick = {
                                when (state.selectedSegment) {
                                    PlanSegment.WALLETS -> openCreateWallet()
                                    PlanSegment.BUDGETS -> openPlanEditor(PlanEditorMode.BUDGET_50_30_20)
                                    PlanSegment.GOALS -> openPlanEditor(PlanEditorMode.GOAL)
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        MoneyHeaderIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Open settings",
                            onClick = { onEvent(PlanUiEvent.OpenSettings) }
                        )
                    }
                }

                MoneySegmentedControl(
                    options = PlanSegment.entries.map { it.label },
                    selectedIndex = state.selectedSegment.ordinal,
                    onSelect = { idx ->
                        val segment = PlanSegment.entries.getOrElse(idx) { PlanSegment.WALLETS }
                        onEvent(PlanUiEvent.SelectSegment(segment))
                    }
                )
            }
        }

        when (state.selectedSegment) {
            PlanSegment.WALLETS -> {
                item(key = "net_worth_card") {
                    NetWorthSummaryCard(
                        assetsMinor = state.netWorth.assetsMinor,
                        liabilitiesMinor = state.netWorth.liabilitiesMinor,
                        netWorthMinor = state.netWorth.netWorthMinor,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts
                    )
                }

                if (state.allWallets.isEmpty()) {
                    item(key = "wallets_empty") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No wallets yet",
                            subtitle = "Add your cash, GCash, Maya, bank accounts, or credit cards to track Net Worth.",
                            actionLabel = "Add Wallet",
                            onAction = ::openCreateWallet
                        )
                    }
                } else {
                    if (state.cashEWalletGroup.isNotEmpty()) {
                        item(key = "header_cash_ewallets") {
                            SectionMicroHeader(
                                title = "Cash & E-Wallets",
                                trailingText = CurrencyFormatter.formatCompactMoney(
                                    state.cashEWalletGroup.sumOf { it.currentBalanceMinor },
                                    state.currencyCode,
                                    state.hideAmounts
                                )
                            )
                        }
                        items(
                            items = state.cashEWalletGroup,
                            key = { "wallet_cash_${it.wallet.id}" }
                        ) { item ->
                            StandardWalletBrandCard(
                                item = item,
                                currencyCode = state.currencyCode,
                                hideAmounts = state.hideAmounts,
                                onClick = { selectedWalletForDetailId = item.wallet.id }
                            )
                        }
                    }

                    if (state.bankVaultGroup.isNotEmpty()) {
                        item(key = "header_banks_vaults") {
                            SectionMicroHeader(
                                title = "Banks & Savings Vaults",
                                trailingText = CurrencyFormatter.formatCompactMoney(
                                    state.bankVaultGroup.sumOf { it.currentBalanceMinor },
                                    state.currencyCode,
                                    state.hideAmounts
                                )
                            )
                        }
                        items(
                            items = state.bankVaultGroup,
                            key = { "wallet_bank_${it.wallet.id}" }
                        ) { item ->
                            StandardWalletBrandCard(
                                item = item,
                                currencyCode = state.currencyCode,
                                hideAmounts = state.hideAmounts,
                                onClick = { selectedWalletForDetailId = item.wallet.id }
                            )
                        }
                    }

                    if (state.creditCardGroup.isNotEmpty()) {
                        item(key = "header_credit_cards") {
                            SectionMicroHeader(
                                title = "Credit Cards",
                                trailingText = CurrencyFormatter.formatCompactMoney(
                                    state.creditCardGroup.sumOf { it.liabilityOwedMinor },
                                    state.currencyCode,
                                    state.hideAmounts
                                )
                            )
                        }
                        items(
                            items = state.creditCardGroup,
                            key = { "wallet_cc_${it.wallet.id}" }
                        ) { item ->
                            CreditCardWalletCard(
                                item = item,
                                currencyCode = state.currencyCode,
                                hideAmounts = state.hideAmounts,
                                onPayCard = {
                                    onEvent(
                                        PlanUiEvent.PayCreditCard(
                                            creditCardWalletId = item.wallet.id,
                                            owedMinor = item.liabilityOwedMinor
                                        )
                                    )
                                },
                                onClick = { selectedWalletForDetailId = item.wallet.id }
                            )
                        }
                    }
                }
            }

            PlanSegment.BUDGETS -> {
                item(key = "monthly_budget_card") {
                    MonthlyBudgetOverviewCard(
                        spentMinor = state.totalMonthlySpentMinor,
                        limitMinor = state.totalMonthlyBudgetLimitMinor,
                        rolloverDeltaMinor = state.overallBudget?.rolloverDeltaMinor ?: 0L,
                        dailyAllowanceMinor = state.safeToSpend.dailyAllowanceMinor,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts,
                        onOpenAutoBudget = { openPlanEditor(PlanEditorMode.BUDGET_50_30_20) }
                    )
                }

                item(key = "header_category_caps") {
                    SectionMicroHeader(
                        title = "Category Caps",
                        trailingText = if (state.categoryBudgets.isNotEmpty()) {
                            "${state.categoryBudgets.size} active"
                        } else null
                    )
                }

                if (state.categoryBudgets.isEmpty()) {
                    item(key = "category_caps_empty") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "No category caps set",
                            subtitle = "Generate a balanced 50/30/20 budget across Needs, Wants, and Savings in one tap.",
                            actionLabel = "50/30/20 Auto",
                            onAction = { openPlanEditor(PlanEditorMode.BUDGET_50_30_20) }
                        )
                    }
                } else {
                    item(key = "category_caps_group") {
                        val fallbackAccent = MaterialTheme.colorScheme.primary
                        val finance = MaterialTheme.financeColors
                        GroupedCardContainer {
                            state.categoryBudgets.forEachIndexed { index, item ->
                                if (index > 0) {
                                    GroupedCardDivider()
                                }
                                val accent = item.category?.colorHex?.let {
                                    parseHexColorOrDefault(it, fallbackAccent)
                                } ?: fallbackAccent
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CategoryProgressBar(
                                        label = item.title,
                                        spentMinor = item.spentMinor,
                                        limitMinor = item.effectiveLimitMinor,
                                        accentColor = accent,
                                        currencyCode = state.currencyCode,
                                        masked = state.hideAmounts,
                                        warningThresholdPct = item.budget.alertThresholdPct
                                    )
                                    if (item.rolloverDeltaMinor != 0L) {
                                        val deltaText = CurrencyFormatter.formatMoney(
                                            amountMinor = item.rolloverDeltaMinor,
                                            currencyCode = state.currencyCode,
                                            showSign = true,
                                            masked = state.hideAmounts
                                        )
                                        val effectiveText = CurrencyFormatter.formatMoney(
                                            amountMinor = item.effectiveLimitMinor,
                                            currencyCode = state.currencyCode,
                                            masked = state.hideAmounts
                                        )
                                        Text(
                                            text = "Rollover $deltaText (Effective $effectiveText)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (item.rolloverDeltaMinor > 0L) {
                                                finance.incomeGreen
                                            } else {
                                                finance.expenseRed
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "header_bills") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SectionMicroHeader(
                                title = "Bills & Subscriptions",
                                trailingText = if (state.bills.isNotEmpty()) {
                                    val unpaidCount = state.bills.count { it.status != BillStatus.PAID && it.bill.isActive }
                                    if (unpaidCount > 0) "$unpaidCount due" else "All paid"
                                } else null
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        MoneyFilterPill(
                            label = "+ Bill",
                            selected = false,
                            onClick = { openPlanEditor(PlanEditorMode.BILL) }
                        )
                    }
                }

                if (state.bills.isEmpty()) {
                    item(key = "bills_empty") {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = "No recurring bills yet",
                            subtitle = "Track rent, utilities, internet, and subscriptions so Safe-to-Spend reserves them automatically.",
                            actionLabel = "Add Bill",
                            onAction = { openPlanEditor(PlanEditorMode.BILL) }
                        )
                    }
                } else {
                    item(key = "bills_group") {
                        GroupedCardContainer {
                            state.bills.forEachIndexed { index, billItem ->
                                if (index > 0) {
                                    GroupedCardDivider()
                                }
                                BillSubscriptionRow(
                                    item = billItem,
                                    currencyCode = state.currencyCode,
                                    hideAmounts = state.hideAmounts,
                                    onMarkPaid = { onEvent(PlanUiEvent.MarkBillPaid(billItem.bill.id)) },
                                    onClick = { openPlanEditor(PlanEditorMode.BILL, bill = billItem.bill) }
                                )
                            }
                        }
                    }
                }
            }

            PlanSegment.GOALS -> {
                item(key = "goals_summary_strip") {
                    TotalEarmarkedSavingsCard(
                        earmarkedMinor = state.totalEarmarkedSavingsMinor,
                        targetTotalMinor = state.totalGoalsTargetMinor,
                        goalCount = state.goals.size,
                        currencyCode = state.currencyCode,
                        hideAmounts = state.hideAmounts,
                        onAddGoal = { openPlanEditor(PlanEditorMode.GOAL) }
                    )
                }

                if (state.goals.isEmpty()) {
                    item(key = "goals_empty") {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Savings,
                            title = "No savings goals yet",
                            subtitle = "Earmark funds for an emergency reserve, travel, or big purchase and track your monthly pace.",
                            actionLabel = "Create Goal",
                            onAction = { openPlanEditor(PlanEditorMode.GOAL) }
                        )
                    }
                } else {
                    items(
                        items = state.goals,
                        key = { "goal_${it.goal.id}" }
                    ) { goalProgress ->
                        SavingsGoalCard(
                            progress = goalProgress,
                            currencyCode = state.currencyCode,
                            hideAmounts = state.hideAmounts,
                            onContribute = { contributingGoalId = goalProgress.goal.id },
                            onClick = { openPlanEditor(PlanEditorMode.GOAL, goal = goalProgress.goal) }
                        )
                    }
                }
            }
        }
    }

    val selectedWallet = selectedWalletForDetailId?.let { id ->
        state.allWallets.firstOrNull { it.wallet.id == id }
    }
    if (selectedWallet != null) {
        WalletDetailSheet(
            walletWithBalance = selectedWallet,
            currencyCode = state.currencyCode,
            hideAmounts = state.hideAmounts,
            onReconcile = { walletId, targetBalanceMinor, note ->
                onEvent(PlanUiEvent.ReconcileWallet(walletId, targetBalanceMinor, note))
            },
            onEdit = {
                selectedWalletForDetailId = null
                editingWalletId = selectedWallet.wallet.id
                showWalletEditor = true
            },
            onPayCard = if (selectedWallet.wallet.type == com.improvement.moneytracker.core.model.WalletType.CREDIT_CARD) {
                { id, owed -> onEvent(PlanUiEvent.PayCreditCard(id, owed)) }
            } else null,
            onArchive = { id -> onEvent(PlanUiEvent.ArchiveWallet(id, true)) },
            onDismiss = { selectedWalletForDetailId = null }
        )
    }

    if (showWalletEditor) {
        val editingWallet = editingWalletId?.let { id ->
            state.allWallets.firstOrNull { it.wallet.id == id }?.wallet
        }
        WalletEditorSheet(
            initialWallet = editingWallet,
            currencyCode = state.currencyCode,
            onSave = { wallet -> onEvent(PlanUiEvent.SaveWallet(wallet)) },
            onDelete = if (editingWallet != null) {
                { id -> onEvent(PlanUiEvent.DeleteWallet(id)) }
            } else null,
            onDismiss = {
                showWalletEditor = false
                editingWalletId = null
            }
        )
    }

    if (showPlanEditor) {
        val editingBill = editingBillId?.let { id ->
            state.bills.firstOrNull { it.bill.id == id }?.bill
        }
        val editingGoal = editingGoalId?.let { id ->
            state.goals.firstOrNull { it.goal.id == id }?.goal
        }
        BudgetBillGoalEditorSheet(
            initialMode = planEditorMode,
            currencyCode = state.currencyCode,
            defaultMonthlyIncomeMinor = state.monthlyIncomeMinor,
            defaultRolloverEnabled = state.overallBudget?.budget?.rolloverEnabled
                ?: state.categoryBudgets.any { it.budget.rolloverEnabled },
            expenseCategories = state.expenseCategories,
            wallets = state.allWallets,
            initialBill = editingBill,
            initialGoal = editingGoal,
            onApplyAutoBudget = { income, allocations, rolloverEnabled ->
                onEvent(PlanUiEvent.ApplyAutoBudget(income, allocations, rolloverEnabled))
            },
            onSaveBill = { bill -> onEvent(PlanUiEvent.SaveBill(bill)) },
            onDeleteBill = if (editingBill != null) {
                { id -> onEvent(PlanUiEvent.DeleteBill(id)) }
            } else null,
            onSaveGoal = { goal -> onEvent(PlanUiEvent.SaveGoal(goal)) },
            onDeleteGoal = if (editingGoal != null) {
                { id -> onEvent(PlanUiEvent.DeleteGoal(id)) }
            } else null,
            onDismiss = {
                showPlanEditor = false
                editingBillId = null
                editingGoalId = null
            }
        )
    }

    val goalToContribute = contributingGoalId?.let { id ->
        state.goals.firstOrNull { it.goal.id == id }
    }
    if (goalToContribute != null) {
        GoalContributeSheet(
            goalProgress = goalToContribute,
            wallets = state.allWallets,
            currencyCode = state.currencyCode,
            hideAmounts = state.hideAmounts,
            onContribute = { amountMinor, sourceWalletId, note ->
                onEvent(
                    PlanUiEvent.ContributeToGoal(
                        goalId = goalToContribute.goal.id,
                        amountMinor = amountMinor,
                        sourceWalletId = sourceWalletId,
                        note = note
                    )
                )
            },
            onDismiss = { contributingGoalId = null }
        )
    }
}

@Composable
private fun NetWorthSummaryCard(
    assetsMinor: Long,
    liabilitiesMinor: Long,
    netWorthMinor: Long,
    currencyCode: String,
    hideAmounts: Boolean
) {
    val finance = MaterialTheme.financeColors
    MoneyCard {
        Text(
            text = "Net Worth",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        RichCurrencyText(
            amountMinor = netWorthMinor,
            currencyCode = currencyCode,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (netWorthMinor < 0L) finance.expenseRed else MaterialTheme.colorScheme.onSurface,
            masked = hideAmounts
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = finance.cardBorder)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Total Assets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RichCurrencyText(
                    amountMinor = assetsMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = finance.incomeGreen,
                    masked = hideAmounts
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Liabilities (CC)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RichCurrencyText(
                    amountMinor = liabilitiesMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (liabilitiesMinor > 0L) finance.expenseRed else MaterialTheme.colorScheme.onSurface,
                    masked = hideAmounts
                )
            }
        }
    }
}

@Composable
private fun StandardWalletBrandCard(
    item: WalletWithBalance,
    currencyCode: String,
    hideAmounts: Boolean,
    onClick: () -> Unit
) {
    val accent = parseHexColorOrDefault(item.wallet.colorHex, MaterialTheme.colorScheme.primary)
    WalletBrandCard(
        name = item.wallet.name,
        typeLabel = item.wallet.type.label,
        balanceMinor = item.currentBalanceMinor,
        accentColor = accent,
        currencyCode = currencyCode,
        masked = hideAmounts,
        excludedFromSafeToSpend = !item.wallet.includeInSafeToSpend,
        onClick = onClick
    )
}

@Composable
private fun CreditCardWalletCard(
    item: WalletWithBalance,
    currencyCode: String,
    hideAmounts: Boolean,
    onPayCard: () -> Unit,
    onClick: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val wallet = item.wallet
    val accent = parseHexColorOrDefault(wallet.colorHex, MaterialTheme.colorScheme.tertiary)
    val owedMinor = item.liabilityOwedMinor
    val utilPct = item.utilizationPct
    val utilProgress = (utilPct / 100f).coerceIn(0f, 1f)
    val barColor = when {
        utilPct >= 75 -> finance.expenseRed
        utilPct >= 30 -> finance.warningAmber
        else -> accent
    }
    val dueText = wallet.dueDay?.let { "Due ${formatOrdinalDay(it)}" } ?: "No due day"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, finance.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${wallet.type.label} • $dueText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RichCurrencyText(
                            amountMinor = if (owedMinor > 0L) owedMinor else item.currentBalanceMinor,
                            currencyCode = currencyCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (owedMinor > 0L) finance.expenseRed else MaterialTheme.colorScheme.onSurface,
                            explicitSign = if (owedMinor > 0L) "-" else null,
                            masked = hideAmounts
                        )
                        MoneyFilterPill(
                            label = "Pay Card",
                            selected = true,
                            onClick = onPayCard
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Utilization $utilPct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        wallet.creditLimitMinor?.let { limit ->
                            Text(
                                text = "Limit ${CurrencyFormatter.formatCompactMoney(limit, currencyCode, hideAmounts)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { utilProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = barColor,
                        trackColor = barColor.copy(alpha = 0.16f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyBudgetOverviewCard(
    spentMinor: Long,
    limitMinor: Long,
    rolloverDeltaMinor: Long,
    dailyAllowanceMinor: Long,
    currencyCode: String,
    hideAmounts: Boolean,
    onOpenAutoBudget: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val isOver = limitMinor > 0L && spentMinor > limitMinor
    MoneyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SafeToSpendRing(
                spentMinor = spentMinor,
                allowanceMinor = limitMinor.coerceAtLeast(1L),
                currencyCode = currencyCode,
                masked = hideAmounts,
                centerSubtitle = when {
                    limitMinor <= 0L -> "no cap set"
                    isOver -> "over budget"
                    else -> "left in cycle"
                }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Monthly Budget",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Spent this cycle",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RichCurrencyText(
                        amountMinor = spentMinor,
                        currencyCode = currencyCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isOver) finance.expenseRed else MaterialTheme.colorScheme.onSurface,
                        masked = hideAmounts
                    )
                    if (rolloverDeltaMinor != 0L) {
                        Text(
                            text = "${
                                CurrencyFormatter.formatMoney(
                                    amountMinor = rolloverDeltaMinor,
                                    currencyCode = currencyCode,
                                    showSign = true,
                                    masked = hideAmounts
                                )
                            } rollover",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (rolloverDeltaMinor > 0L) {
                                finance.incomeGreen
                            } else {
                                finance.expenseRed
                            }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Daily safe pace",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${CurrencyFormatter.formatMoney(dailyAllowanceMinor, currencyCode, masked = hideAmounts)} / day",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = finance.incomeGreen
                    )
                }

                MoneyFilterPill(
                    label = "50/30/20 Auto",
                    selected = true,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenAutoBudget
                )
            }
        }
    }
}

@Composable
private fun BillSubscriptionRow(
    item: BillWithComputedStatus,
    currencyCode: String,
    hideAmounts: Boolean,
    onMarkPaid: () -> Unit,
    onClick: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val bill = item.bill
    val dueLabel = "Due ${formatOrdinalDay(bill.dueDayOfMonth)}"
    val (statusLabel, statusBg, statusFg) = when (item.status) {
        BillStatus.PAID -> Triple(
            "Paid",
            finance.incomeGreen.copy(alpha = 0.16f),
            finance.incomeGreen
        )
        BillStatus.OVERDUE -> Triple(
            "Overdue • $dueLabel",
            finance.expenseRed.copy(alpha = 0.16f),
            finance.expenseRed
        )
        BillStatus.DUE_SOON -> Triple(
            dueLabel,
            finance.warningAmber.copy(alpha = 0.16f),
            finance.warningAmber
        )
        BillStatus.UPCOMING -> Triple(
            dueLabel,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MoneyTokens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = bill.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = bill.frequency.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RichCurrencyText(
                amountMinor = bill.amountMinor,
                currencyCode = currencyCode,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                masked = hideAmounts
            )
            if (item.status != BillStatus.PAID) {
                MoneyFilterPill(
                    label = "Mark Paid",
                    selected = true,
                    leadingIcon = Icons.Rounded.CheckCircle,
                    onClick = onMarkPaid
                )
            }
        }
    }
}

@Composable
private fun TotalEarmarkedSavingsCard(
    earmarkedMinor: Long,
    targetTotalMinor: Long,
    goalCount: Int,
    currencyCode: String,
    hideAmounts: Boolean,
    onAddGoal: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val overallPct = if (targetTotalMinor > 0L) {
        ((earmarkedMinor.toFloat() / targetTotalMinor.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else 0

    MoneyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Total Earmarked Savings",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RichCurrencyText(
                    amountMinor = earmarkedMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = finance.savingsTeal,
                    masked = hideAmounts
                )
                Text(
                    text = if (goalCount > 0) {
                        "$goalCount active goal(s) • $overallPct% of ${
                            CurrencyFormatter.formatCompactMoney(targetTotalMinor, currencyCode, hideAmounts)
                        }"
                    } else {
                        "Start earmarking monthly savings"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            MoneyFilterPill(
                label = "+ Goal",
                selected = true,
                onClick = onAddGoal
            )
        }
    }
}

@Composable
private fun SavingsGoalCard(
    progress: SavingsGoalProgress,
    currencyCode: String,
    hideAmounts: Boolean,
    onContribute: () -> Unit,
    onClick: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val goal = progress.goal
    val accent = parseHexColorOrDefault(goal.colorHex, finance.goalGold)
    val pct = (progress.progressRatio * 100f).roundToInt().coerceIn(0, 100)

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }
    val targetDateLabel = remember(goal.targetEpochDay) {
        goal.targetEpochDay?.let { "Target: ${LocalDate.ofEpochDay(it).format(dateFormatter)}" }
            ?: "Flexible timeline"
    }

    MoneyCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = targetDateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = if (goal.isCompleted) {
                    finance.incomeGreen.copy(alpha = 0.16f)
                } else {
                    accent.copy(alpha = 0.16f)
                }
            ) {
                Text(
                    text = if (goal.isCompleted) "Completed" else "$pct%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (goal.isCompleted) finance.incomeGreen else accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { progress.progressRatio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (goal.isCompleted) finance.incomeGreen else accent,
            trackColor = accent.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${CurrencyFormatter.formatMoney(goal.savedAmountMinor, currencyCode, masked = hideAmounts)} / ${
                        CurrencyFormatter.formatMoney(goal.targetAmountMinor, currencyCode, masked = hideAmounts)
                    }",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val paceText = progress.monthlyPaceNeededMinor?.let { pace ->
                    if (pace > 0L) {
                        "${CurrencyFormatter.formatMoney(pace, currencyCode, masked = hideAmounts)}/mo pace"
                    } else {
                        "Goal funded"
                    }
                } ?: "${CurrencyFormatter.formatMoney(progress.remainingMinor, currencyCode, masked = hideAmounts)} left"
                Text(
                    text = paceText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            MoneySecondaryTonalButton(
                onClick = onContribute,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Contribute",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalContributeSheet(
    goalProgress: SavingsGoalProgress,
    wallets: List<WalletWithBalance>,
    currencyCode: String,
    hideAmounts: Boolean,
    onContribute: (amountMinor: Long, sourceWalletId: Long?, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by rememberSaveable(goalProgress.goal.id) { mutableStateOf("1000") }
    var note by rememberSaveable(goalProgress.goal.id) { mutableStateOf("") }
    var sourceWalletId by rememberSaveable(goalProgress.goal.id) {
        mutableStateOf<Long?>(wallets.firstOrNull { it.wallet.id != goalProgress.goal.linkedWalletId }?.wallet?.id)
    }

    val parsedAmount = remember(amountText) { parsePositiveMinorOrNull(amountText) }

    MoneyModalBottomSheet(
        title = "Contribute to ${goalProgress.goal.name}",
        subtitle = "${CurrencyFormatter.formatMoney(goalProgress.remainingMinor, currencyCode, masked = hideAmounts)} remaining",
        onDismiss = onDismiss,
        footer = {
            MoneyPrimaryButton(
                onClick = {
                    val amount = parsedAmount ?: return@MoneyPrimaryButton
                    onContribute(amount, sourceWalletId, note)
                    onDismiss()
                },
                enabled = parsedAmount != null && parsedAmount > 0L,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Add Contribution",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Contribution (${CurrencyFormatter.symbolFor(currencyCode)})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(500_00L, 1_000_00L, 2_500_00L, 5_000_00L).forEach { preset ->
                MoneyFilterPill(
                    label = "+${CurrencyFormatter.formatCompactMoney(preset, currencyCode)}",
                    selected = parsedAmount == preset,
                    onClick = { amountText = ExpressionEvaluator.formatMinorAsInput(preset) }
                )
            }
        }

        if (wallets.isNotEmpty() && goalProgress.goal.linkedWalletId != null) {
            SectionMicroHeader(title = "Transfer From Wallet (Optional)")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MoneyFilterPill(
                    label = "Track Only",
                    selected = sourceWalletId == null,
                    onClick = { sourceWalletId = null }
                )
                wallets.filter { it.wallet.id != goalProgress.goal.linkedWalletId }.forEach { wb ->
                    MoneyFilterPill(
                        label = wb.wallet.name,
                        selected = sourceWalletId == wb.wallet.id,
                        onClick = { sourceWalletId = wb.wallet.id }
                    )
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            placeholder = { Text("e.g. Payday earmark") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
