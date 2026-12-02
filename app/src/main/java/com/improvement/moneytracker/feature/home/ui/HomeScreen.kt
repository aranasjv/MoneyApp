package com.improvement.moneytracker.feature.home.ui

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.ledger.ui.TransactionDetailSheet
import com.improvement.moneytracker.feature.ledger.ui.TransactionGroupedRow
import com.improvement.moneytracker.feature.ledger.ui.parseColorHex
import com.improvement.moneytracker.feature.quickadd.ui.QuickAddPrefill
import com.improvement.moneytracker.feature.quickadd.ui.toQuickAddPrefill
import com.improvement.moneytracker.ui.components.BudgetStatusBadge
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SafeToSpendRing
import com.improvement.moneytracker.ui.components.SectionHeader
import com.improvement.moneytracker.ui.components.WalletBrandCard
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.PinkEncouragementBanner
import com.improvement.moneytracker.ui.theme.PinkFloatingSparklesOverlay
import com.improvement.moneytracker.ui.theme.financeColors
import com.improvement.moneytracker.ui.theme.heroGradientForTheme
import kotlin.math.abs

@Composable
fun HomeRoute(
    onOpenQuickAdd: (QuickAddPrefill) -> Unit,
    onOpenCoachSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateToLedger: () -> Unit,
    onNavigateToPlan: () -> Unit,
    onShowMessage: (message: String, undoTransactionId: Long?) -> Unit = { _, _ -> },
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.ShowMessage -> onShowMessage(effect.message, effect.undoTransactionId)
                HomeEffect.OpenSettings -> onOpenSettings()
                HomeEffect.OpenCoachSheet -> onOpenCoachSheet()
                HomeEffect.NavigateToLedger -> onNavigateToLedger()
                HomeEffect.NavigateToPlan -> onNavigateToPlan()
                is HomeEffect.OpenQuickAddExpense -> onOpenQuickAdd(
                    QuickAddPrefill(
                        type = TransactionType.EXPENSE,
                        walletId = effect.walletId
                    )
                )
                is HomeEffect.OpenQuickAddTransfer -> onOpenQuickAdd(
                    QuickAddPrefill(
                        type = TransactionType.TRANSFER,
                        walletId = effect.fromWalletId
                    )
                )
                is HomeEffect.OpenQuickAddPayBill -> {
                    val bill = effect.bill.bill
                    onOpenQuickAdd(
                        QuickAddPrefill(
                            type = TransactionType.EXPENSE,
                            amountMinor = bill.amountMinor,
                            walletId = bill.walletId,
                            categoryId = bill.categoryId,
                            merchant = bill.name,
                            note = "Bill payment",
                            billId = bill.id
                        )
                    )
                }
                is HomeEffect.OpenEditTransaction -> onOpenQuickAdd(effect.transaction.toQuickAddPrefill())
            }
        }
    }

    HomeScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        contentPadding = contentPadding,
        modifier = modifier
    )
}

@VisibleForTesting
@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    onEvent: (HomeUiEvent) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    when (uiState) {
        HomeUiState.Loading -> {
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

        is HomeUiState.Error -> {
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
                    title = "Couldn't load your summary",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(HomeUiEvent.Retry) }
                )
            }
        }

        is HomeUiState.Success -> {
            HomeSuccessContent(
                data = uiState.data,
                onEvent = onEvent,
                contentPadding = contentPadding,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun HomeSuccessContent(
    data: HomeData,
    onEvent: (HomeUiEvent) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "home_header") {
                HomeHeader(data = data, onEvent = onEvent)
            }

            if (data.themeMode == ThemeMode.PINK) {
                item(key = "pink_banner") {
                    PinkEncouragementBanner(
                        spendStatus = data.safeToSpend.status,
                        streakDays = data.safeToSpend.onBudgetStreakDays
                    )
                }
            }

            data.priorityBill?.let { bill ->
                item(key = "priority_bill") {
                    PriorityBillStrip(
                        billWithStatus = bill,
                        currencyCode = data.currencyCode,
                        masked = data.privacyMasked,
                        isPaying = data.isPayingBill,
                        onPay = { onEvent(HomeUiEvent.PayBill(bill.bill.id)) },
                        onInspect = { onEvent(HomeUiEvent.OpenPayBillSheet(bill)) }
                    )
                }
            }

            item(key = "hero_safe_to_spend") {
                SafeToSpendCard(data = data)
            }

            item(key = "coach_teaser") {
                CoachTeaserRow(
                    insight = data.coachInsight,
                    onClick = { onEvent(HomeUiEvent.OpenCoachSheet) }
                )
            }

            if (data.wallets.isNotEmpty()) {
                item(key = "wallets_carousel") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Wallets",
                            actionLabel = "Manage",
                            onAction = { onEvent(HomeUiEvent.OpenManageWallets) }
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(
                                items = data.wallets,
                                key = { "wallet_${it.wallet.id}" }
                            ) { item ->
                                val wallet = item.wallet
                                val isCc = wallet.type == WalletType.CREDIT_CARD
                                val displayBalance = if (isCc) item.liabilityOwedMinor else item.currentBalanceMinor
                                val subtitle = if (isCc && wallet.creditLimitMinor != null) {
                                    "${item.utilizationPct}% used"
                                } else {
                                    null
                                }
                                WalletBrandCard(
                                    name = wallet.name,
                                    typeLabel = wallet.type.label,
                                    balanceMinor = displayBalance,
                                    accentColor = parseColorHex(wallet.colorHex, MaterialTheme.colorScheme.primary),
                                    currencyCode = wallet.currencyCode,
                                    masked = data.privacyMasked,
                                    isLiability = isCc,
                                    excludedFromSafeToSpend = !wallet.includeInSafeToSpend,
                                    subtitle = subtitle,
                                    onClick = { onEvent(HomeUiEvent.InspectWallet(item)) },
                                    modifier = Modifier.width(244.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "recent_header") {
                SectionHeader(
                    title = "Recent Transactions",
                    actionLabel = if (data.recentTransactions.isNotEmpty()) "See All" else null,
                    onAction = if (data.recentTransactions.isNotEmpty()) {
                        { onEvent(HomeUiEvent.OpenAllTransactions) }
                    } else {
                        null
                    }
                )
            }

            if (data.recentTransactions.isEmpty()) {
                item(key = "recent_empty") {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No transactions yet",
                        subtitle = "Log your first expense in 3 seconds to start tracking your daily Safe-to-Spend pace.",
                        actionLabel = "Add First Expense",
                        onAction = { onEvent(HomeUiEvent.OpenAddFirstExpense) }
                    )
                }
            } else {
                item(key = "recent_grouped_card") {
                    GroupedCardContainer {
                        data.recentTransactions.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                GroupedCardDivider(startIndent = 64.dp)
                            }
                            TransactionGroupedRow(
                                item = item,
                                currencyCode = data.currencyCode,
                                masked = data.privacyMasked,
                                onClick = { onEvent(HomeUiEvent.InspectTransaction(item)) }
                            )
                        }
                    }
                }
            }
        }

        data.inspectingWallet?.let { wallet ->
            WalletQuickInspectSheet(
                walletWithBalance = wallet,
                masked = data.privacyMasked,
                onDismiss = { onEvent(HomeUiEvent.DismissInspectWallet) },
                onLogExpense = { onEvent(HomeUiEvent.QuickExpenseFromWallet(wallet.wallet.id)) },
                onTransfer = { onEvent(HomeUiEvent.QuickTransferFromWallet(wallet.wallet.id)) },
                onManageInPlan = { onEvent(HomeUiEvent.OpenManageWallets) }
            )
        }

        data.inspectingTransaction?.let { txItem ->
            TransactionDetailSheet(
                item = txItem,
                categoriesById = data.categoriesById,
                currencyCode = data.currencyCode,
                masked = data.privacyMasked,
                onDismiss = { onEvent(HomeUiEvent.DismissInspectTransaction) },
                onEdit = { tx -> onEvent(HomeUiEvent.EditTransaction(tx)) },
                onDelete = { tx -> onEvent(HomeUiEvent.DeleteTransaction(tx)) }
            )
        }
    }
}

@Composable
private fun HomeHeader(
    data: HomeData,
    onEvent: (HomeUiEvent) -> Unit
) {
    val finance = MaterialTheme.financeColors
    val themeIcon = when (data.themeMode) {
        ThemeMode.LIGHT -> Icons.Rounded.LightMode
        ThemeMode.DARK -> Icons.Rounded.DarkMode
        ThemeMode.PINK -> Icons.Rounded.Favorite
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = data.greetingTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = data.dateSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    onClick = { onEvent(HomeUiEvent.ToggleLedgerSlot) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = data.activeLedgerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (data.safeToSpend.onBudgetStreakDays > 0) {
                Surface(
                    shape = CircleShape,
                    color = finance.warningAmber.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "On-budget streak",
                            tint = finance.warningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${data.safeToSpend.onBudgetStreakDays}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = finance.warningAmber
                        )
                    }
                }
            }

            MoneyHeaderIconButton(
                icon = if (data.privacyMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (data.privacyMasked) "Show amounts" else "Hide amounts",
                onClick = { onEvent(HomeUiEvent.ToggleBalanceMask) }
            )

            MoneyHeaderIconButton(
                icon = themeIcon,
                contentDescription = "Cycle theme",
                onClick = { onEvent(HomeUiEvent.CycleTheme) }
            )

            MoneyHeaderIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Open Settings",
                onClick = { onEvent(HomeUiEvent.OpenSettings) }
            )
        }
    }
}

@Composable
private fun PriorityBillStrip(
    billWithStatus: BillWithComputedStatus,
    currencyCode: String,
    masked: Boolean,
    isPaying: Boolean,
    onPay: () -> Unit,
    onInspect: () -> Unit
) {
    val finance = MaterialTheme.financeColors
    val isOverdue = billWithStatus.status == BillStatus.OVERDUE
    val accent = if (isOverdue) finance.expenseRed else finance.warningAmber
    val icon = if (isOverdue) Icons.Rounded.WarningAmber else Icons.Rounded.NotificationsActive
    val dueLabel = when {
        billWithStatus.daysUntilDue < 0L -> "Overdue by ${abs(billWithStatus.daysUntilDue)}d"
        billWithStatus.daysUntilDue == 0L -> "Due today"
        billWithStatus.daysUntilDue == 1L -> "Due tomorrow"
        else -> "Due in ${billWithStatus.daysUntilDue}d"
    }
    val amountText = CurrencyFormatter.formatMoney(
        amountMinor = billWithStatus.bill.amountMinor,
        currencyCode = currencyCode,
        masked = masked
    )

    Surface(
        onClick = onInspect,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${billWithStatus.bill.name} • $amountText",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dueLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            MoneySecondaryTonalButton(
                onClick = onPay,
                enabled = !isPaying,
                pillShape = true,
                containerColor = accent,
                contentColor = Color.White
            ) {
                Text(
                    text = if (isPaying) "..." else "Pay",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SafeToSpendCard(data: HomeData) {
    val finance = MaterialTheme.financeColors
    val safe = data.safeToSpend
    val cashflow = data.monthlyCashflow
    val miniCardBg = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MoneyTokens.CardCornerRadius),
        color = Color.Transparent,
        border = BorderStroke(1.dp, finance.cardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradientForTheme(data.themeMode))
        ) {
            if (data.themeMode == ThemeMode.PINK) {
                PinkFloatingSparklesOverlay(modifier = Modifier.matchParentSize())
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Safe to Spend Today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (safe.isLiquidCashFallback) {
                                "Liquid cash pace • ${safe.remainingDaysInCycle}d left"
                            } else {
                                "Cycle left: ${
                                    CurrencyFormatter.formatCompactMoney(
                                        safe.cycleBudgetRemainingMinor,
                                        data.currencyCode,
                                        data.privacyMasked
                                    )
                                } • ${safe.remainingDaysInCycle}d left"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BudgetStatusBadge(status = safe.status)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SafeToSpendRing(
                        spentMinor = safe.todaySpendMinor,
                        allowanceMinor = safe.dailyAllowanceMinor,
                        currencyCode = data.currencyCode,
                        masked = data.privacyMasked,
                        status = safe.status,
                        centerSubtitle = if (safe.overPaceMinor > 0L) "over pace" else "left today"
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
                            color = miniCardBg,
                            border = BorderStroke(1.dp, finance.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Income",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                RichCurrencyText(
                                    amountMinor = cashflow.incomeMinor,
                                    currencyCode = data.currencyCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = finance.incomeGreen,
                                    fontWeight = FontWeight.Bold,
                                    masked = data.privacyMasked
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
                            color = miniCardBg,
                            border = BorderStroke(1.dp, finance.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Expense",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                RichCurrencyText(
                                    amountMinor = cashflow.expenseMinor,
                                    currencyCode = data.currencyCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = finance.expenseRed,
                                    fontWeight = FontWeight.Bold,
                                    masked = data.privacyMasked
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
private fun CoachTeaserRow(
    insight: FinanceCoachInsight,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Finance Coach",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = insight.headline,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = insight.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open Finance Coach",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WalletQuickInspectSheet(
    walletWithBalance: WalletWithBalance,
    masked: Boolean,
    onDismiss: () -> Unit,
    onLogExpense: () -> Unit,
    onTransfer: () -> Unit,
    onManageInPlan: () -> Unit
) {
    val wallet = walletWithBalance.wallet
    val finance = MaterialTheme.financeColors
    val isCc = wallet.type == WalletType.CREDIT_CARD
    val balanceToShow = if (isCc) walletWithBalance.liabilityOwedMinor else walletWithBalance.currentBalanceMinor

    MoneyModalBottomSheet(
        title = wallet.name,
        subtitle = wallet.type.label,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneySecondaryTonalButton(
                    onClick = onTransfer,
                    height = MoneyTokens.PrimaryCtaHeight,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Transfer", fontWeight = FontWeight.SemiBold)
                }
                MoneyPrimaryButton(
                    onClick = onLogExpense,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Log Expense", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) {
        WalletBrandCard(
            name = wallet.name,
            typeLabel = wallet.type.label,
            balanceMinor = balanceToShow,
            accentColor = parseColorHex(wallet.colorHex, MaterialTheme.colorScheme.primary),
            currencyCode = wallet.currencyCode,
            masked = masked,
            isLiability = isCc,
            excludedFromSafeToSpend = !wallet.includeInSafeToSpend,
            subtitle = if (isCc && wallet.creditLimitMinor != null) {
                "${walletWithBalance.utilizationPct}% of limit"
            } else {
                null
            }
        )

        GroupedCardContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cycle Inflow",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RichCurrencyText(
                    amountMinor = walletWithBalance.monthInflowMinor,
                    currencyCode = wallet.currencyCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = finance.incomeGreen,
                    masked = masked
                )
            }
            GroupedCardDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cycle Outflow",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RichCurrencyText(
                    amountMinor = walletWithBalance.monthOutflowMinor,
                    currencyCode = wallet.currencyCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = finance.expenseRed,
                    masked = masked
                )
            }
            GroupedCardDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onManageInPlan)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Manage wallet & reconciliation in Plan",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
