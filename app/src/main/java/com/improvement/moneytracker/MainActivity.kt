package com.improvement.moneytracker

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.PlanSegment
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.data.repository.InsightsRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.feature.home.ui.HomeRoute
import com.improvement.moneytracker.feature.home.ui.HomeViewModel
import com.improvement.moneytracker.feature.insights.ui.FinanceCoachSheet
import com.improvement.moneytracker.feature.insights.ui.InsightsRoute
import com.improvement.moneytracker.feature.ledger.ui.LedgerRoute
import com.improvement.moneytracker.feature.ledger.ui.LedgerViewModel
import com.improvement.moneytracker.feature.ledger.ui.RecurringRulesSheet
import com.improvement.moneytracker.feature.plan.ui.PlanRoute
import com.improvement.moneytracker.feature.quickadd.ui.QuickAddPrefill
import com.improvement.moneytracker.feature.quickadd.ui.QuickAddTransactionSheet
import com.improvement.moneytracker.feature.quickadd.ui.ReceiptScanSheet
import com.improvement.moneytracker.feature.security.ui.AppLockOverlay
import com.improvement.moneytracker.feature.settings.ui.SettingsRoute
import com.improvement.moneytracker.ui.components.BottomScrollFadeScrim
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import com.improvement.moneytracker.ui.theme.PinkFloatingSparklesOverlay
import com.improvement.moneytracker.ui.theme.financeColors
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@HiltViewModel
class AppShellViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val insightsRepository: InsightsRepository
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settingsRepository.settingsFlow
        .map { it.themeMode }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeMode.LIGHT
        )

    val biometricLockEnabled: StateFlow<Boolean> = settingsRepository.settingsFlow
        .map { it.biometricLockEnabled }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    private val _hasPin = MutableStateFlow(false)
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isSecurityChecked = MutableStateFlow(false)
    val isSecurityChecked: StateFlow<Boolean> = _isSecurityChecked.asStateFlow()

    private val _aiCoachInsight = MutableStateFlow<FinanceCoachInsight?>(null)

    private val localCoachInsight: StateFlow<FinanceCoachInsight> =
        insightsRepository.observeLocalCoachInsight()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = FinanceCoachInsight(
                    headline = "Building your cashflow snapshot",
                    summary = "Add transactions or budgets to generate tailored spending insights.",
                    highlights = emptyList(),
                    suggestions = emptyList(),
                    source = AnalysisSource.LOCAL
                )
            )

    private val _isRefreshingCoach = MutableStateFlow(false)
    val isRefreshingCoach: StateFlow<Boolean> = _isRefreshingCoach.asStateFlow()

    val coachInsight: StateFlow<FinanceCoachInsight> = combine(
        _aiCoachInsight,
        localCoachInsight
    ) { ai, local -> ai ?: local }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FinanceCoachInsight(
                headline = "Building your cashflow snapshot",
                summary = "Add transactions or budgets to generate tailored spending insights.",
                highlights = emptyList(),
                suggestions = emptyList(),
                source = AnalysisSource.LOCAL
            )
        )

    init {
        viewModelScope.launch {
            val snapshot = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
            _hasPin.value = runCatching { settingsRepository.hasPin() }.getOrDefault(false)
            _isLocked.value = snapshot?.biometricLockEnabled == true
            _isSecurityChecked.value = true
        }
    }

    fun refreshSecurityState() {
        viewModelScope.launch {
            _hasPin.value = runCatching { settingsRepository.hasPin() }.getOrDefault(false)
        }
    }

    fun lockIfEnabled() {
        viewModelScope.launch {
            val snapshot = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
            _hasPin.value = runCatching { settingsRepository.hasPin() }.getOrDefault(false)
            if (snapshot?.biometricLockEnabled == true) {
                _isLocked.value = true
            }
        }
    }

    fun unlockApp() {
        _isLocked.value = false
    }

    fun verifyPin(pin: String): Boolean = runBlocking {
        runCatching { settingsRepository.verifyPin(pin) }.getOrDefault(false)
    }

    fun refreshCoach() {
        if (_isRefreshingCoach.value) return
        viewModelScope.launch {
            _isRefreshingCoach.value = true
            runCatching {
                insightsRepository.generateAiCoachInsight()
            }.onSuccess { insight ->
                _aiCoachInsight.value = insight
            }
            _isRefreshingCoach.value = false
        }
    }
}

enum class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LEDGER("ledger", "Ledger", Icons.AutoMirrored.Rounded.ReceiptLong),
    PLAN("plan", "Plan", Icons.Rounded.AccountBalanceWallet),
    INSIGHTS("insights", "Insights", Icons.Rounded.Insights)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val shellViewModel: AppShellViewModel = hiltViewModel()
            val themeMode by shellViewModel.themeMode.collectAsState()

            LaunchedEffect(themeMode) {
                if (themeMode == ThemeMode.DARK) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    )
                }
            }

            MoneyTrackerTheme(themeMode = themeMode) {
                MoneyTrackerAppShell(
                    themeMode = themeMode,
                    shellViewModel = shellViewModel
                )
            }
        }
    }
}

@Composable
fun MoneyTrackerAppShell(
    themeMode: ThemeMode,
    shellViewModel: AppShellViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel(),
    ledgerViewModel: LedgerViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.HOME.route
    val currentDestination = AppDestination.entries.firstOrNull { it.route == currentRoute }
        ?: AppDestination.HOME

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showCoachSheet by rememberSaveable { mutableStateOf(false) }
    var showReceiptScanSheet by rememberSaveable { mutableStateOf(false) }
    var showRecurringRulesSheet by rememberSaveable { mutableStateOf(false) }
    var activeQuickAddPrefill by remember { mutableStateOf<QuickAddPrefill?>(null) }

    var pendingPlanSegment by rememberSaveable { mutableStateOf<PlanSegment?>(null) }
    var activePlanSegment by rememberSaveable { mutableStateOf(PlanSegment.WALLETS) }
    var planAddRequestToken by rememberSaveable { mutableIntStateOf(0) }
    var navBarHeightPx by remember { mutableIntStateOf(0) }

    val isSecurityChecked by shellViewModel.isSecurityChecked.collectAsState()
    val isLocked by shellViewModel.isLocked.collectAsState()
    val hasPin by shellViewModel.hasPin.collectAsState()
    val coachInsight by shellViewModel.coachInsight.collectAsState()
    val isRefreshingCoach by shellViewModel.isRefreshingCoach.collectAsState()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                shellViewModel.lockIfEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun navigateToTab(destination: AppDestination) {
        if (navController.currentDestination?.route == destination.route) return
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showMessageWithUndo(
        message: String,
        undoTransactionId: Long?,
        onUndo: (Long) -> Unit
    ) {
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (undoTransactionId != null) "Undo" else null,
                duration = if (undoTransactionId != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && undoTransactionId != null) {
                onUndo(undoTransactionId)
            }
        }
    }

    val navBarHeightDp = with(density) { navBarHeightPx.toDp() }
    val hasFloatingCluster = currentDestination != AppDestination.INSIGHTS
    val snackbarBottomPadding = if (hasFloatingCluster) {
        navBarHeightDp + MoneyTokens.FloatingActionHeight + MoneyTokens.FloatingChromeGap + 12.dp
    } else {
        navBarHeightDp + 12.dp
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isSecurityChecked) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {}
            return@Box
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { navBarHeightPx = it.height }
                ) {
                    ModernBottomNavBar(
                        currentDestination = currentDestination,
                        themeMode = themeMode,
                        onSelectDestination = { navigateToTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                if (themeMode == ThemeMode.PINK) {
                    PinkFloatingSparklesOverlay(modifier = Modifier.fillMaxSize())
                }

                NavHost(
                    navController = navController,
                    startDestination = AppDestination.HOME.route,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                ) {
                    composable(AppDestination.HOME.route) {
                        HomeRoute(
                            onOpenQuickAdd = { prefill -> activeQuickAddPrefill = prefill },
                            onOpenCoachSheet = {
                                showCoachSheet = true
                                shellViewModel.refreshCoach()
                            },
                            onOpenSettings = { showSettingsSheet = true },
                            onNavigateToLedger = { navigateToTab(AppDestination.LEDGER) },
                            onNavigateToPlan = { navigateToTab(AppDestination.PLAN) },
                            onShowMessage = { msg, undoId ->
                                showMessageWithUndo(msg, undoId) { id ->
                                    homeViewModel.undoDelete(id)
                                }
                            },
                            contentPadding = innerPadding,
                            modifier = Modifier.fillMaxSize(),
                            viewModel = homeViewModel
                        )
                    }

                    composable(AppDestination.LEDGER.route) {
                        LedgerRoute(
                            onOpenQuickAdd = { prefill -> activeQuickAddPrefill = prefill },
                            onShowMessage = { msg, undoId ->
                                showMessageWithUndo(msg, undoId) { id ->
                                    ledgerViewModel.undoDelete(id)
                                }
                            },
                            onOpenRecurringRules = { showRecurringRulesSheet = true },
                            contentPadding = innerPadding,
                            modifier = Modifier.fillMaxSize(),
                            viewModel = ledgerViewModel
                        )
                    }

                    composable(AppDestination.PLAN.route) {
                        val planPadding = PaddingValues(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            top = innerPadding.calculateTopPadding(),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = innerPadding.calculateBottomPadding() +
                                MoneyTokens.FloatingActionHeight +
                                MoneyTokens.FloatingChromeGap
                        )
                        PlanRoute(
                            contentPadding = planPadding,
                            initialSegment = pendingPlanSegment,
                            onConsumedInitialSegment = { pendingPlanSegment = null },
                            addRequestToken = planAddRequestToken,
                            onSelectedSegmentChanged = { activePlanSegment = it },
                            onPayCard = { creditCardWalletId, owedMinor ->
                                activeQuickAddPrefill = QuickAddPrefill(
                                    type = TransactionType.TRANSFER,
                                    amountMinor = owedMinor.takeIf { it > 0L },
                                    toWalletId = creditCardWalletId,
                                    merchant = "Credit Card Payment",
                                    note = "Card balance payment"
                                )
                            },
                            onOpenSettings = { showSettingsSheet = true },
                            snackbarHostState = snackbarHostState,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        )
                    }

                    composable(AppDestination.INSIGHTS.route) {
                        InsightsRoute(
                            contentPadding = innerPadding,
                            onCategoryDrillDown = { categoryId ->
                                ledgerViewModel.selectCategoryFilter(categoryId)
                                navigateToTab(AppDestination.LEDGER)
                            },
                            onOpenDayInLedger = { epochDay ->
                                ledgerViewModel.selectMonthForEpochDay(epochDay)
                                navigateToTab(AppDestination.LEDGER)
                            },
                            onAddTransaction = {
                                activeQuickAddPrefill = QuickAddPrefill(type = TransactionType.EXPENSE)
                            },
                            onOpenSettings = { showSettingsSheet = true },
                            snackbarHostState = snackbarHostState,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        )
                    }
                }

                // Bottom scroll fade scrim above scrolling lists, beneath bottom nav & floating cluster
                BottomScrollFadeScrim(
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Floating Thumb-Zone Action Cluster hovering 6.dp above nav pill
        AnimatedVisibility(
            visible = hasFloatingCluster && navBarHeightPx > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarHeightDp + MoneyTokens.FloatingChromeGap)
        ) {
            FloatingThumbActionCluster(
                currentDestination = currentDestination,
                activePlanSegment = activePlanSegment,
                onOpenQuickAdd = {
                    activeQuickAddPrefill = QuickAddPrefill(type = TransactionType.EXPENSE)
                },
                onOpenReceiptScan = { showReceiptScanSheet = true },
                onPlanAdd = { planAddRequestToken += 1 }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = snackbarBottomPadding)
        )

        // Modal Bottom Sheets
        val prefill = activeQuickAddPrefill
        if (prefill != null) {
            QuickAddTransactionSheet(
                prefill = prefill,
                onDismiss = { activeQuickAddPrefill = null },
                onSaved = { msg ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onOpenReceiptScan = {
                    activeQuickAddPrefill = null
                    showReceiptScanSheet = true
                }
            )
        }

        if (showReceiptScanSheet) {
            ReceiptScanSheet(
                onDismiss = { showReceiptScanSheet = false },
                onSaved = { msg ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onOpenSettings = {
                    showReceiptScanSheet = false
                    showSettingsSheet = true
                }
            )
        }

        if (showRecurringRulesSheet) {
            RecurringRulesSheet(
                onDismiss = { showRecurringRulesSheet = false },
                onShowMessage = { msg ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            )
        }

        if (showCoachSheet) {
            FinanceCoachSheet(
                insight = coachInsight,
                isRefreshing = isRefreshingCoach,
                onRefresh = { shellViewModel.refreshCoach() },
                onOpenSettings = {
                    showCoachSheet = false
                    showSettingsSheet = true
                },
                onDismiss = { showCoachSheet = false }
            )
        }

        if (showSettingsSheet) {
            SettingsRoute(
                onDismiss = {
                    showSettingsSheet = false
                    shellViewModel.refreshSecurityState()
                },
                onOpenRecurringRules = {
                    showSettingsSheet = false
                    showRecurringRulesSheet = true
                },
                onShowSnackbar = { msg ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            )
        }

        // App Lock Gate (cold start + returning from background when enabled)
        AnimatedVisibility(
            visible = isLocked,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AppLockOverlay(
                hasPin = hasPin,
                onVerifyPin = shellViewModel::verifyPin,
                onUnlocked = shellViewModel::unlockApp
            )
        }
    }
}

@Composable
private fun FloatingThumbActionCluster(
    currentDestination: AppDestination,
    activePlanSegment: PlanSegment,
    onOpenQuickAdd: () -> Unit,
    onOpenReceiptScan: () -> Unit,
    onPlanAdd: () -> Unit
) {
    Row(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (currentDestination) {
            AppDestination.HOME, AppDestination.LEDGER -> {
                MoneySecondaryTonalButton(
                    onClick = onOpenReceiptScan,
                    pillShape = true,
                    height = MoneyTokens.FloatingActionHeight,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.72f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Scan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MoneyPrimaryButton(
                    onClick = onOpenQuickAdd,
                    height = MoneyTokens.FloatingActionHeight,
                    modifier = Modifier.weight(1.38f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Transaction",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AppDestination.PLAN -> {
                val ctaLabel = when (activePlanSegment) {
                    PlanSegment.WALLETS -> "Add Wallet"
                    PlanSegment.BUDGETS -> "Add Budget or Bill"
                    PlanSegment.GOALS -> "Add Goal"
                }
                MoneyPrimaryButton(
                    onClick = onPlanAdd,
                    height = MoneyTokens.FloatingActionHeight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AppDestination.INSIGHTS -> Unit
        }
    }
}

@Composable
private fun ModernBottomNavBar(
    currentDestination: AppDestination,
    themeMode: ThemeMode,
    onSelectDestination: (AppDestination) -> Unit
) {
    val activeBg = when (themeMode) {
        ThemeMode.PINK -> MaterialTheme.colorScheme.primaryContainer
        ThemeMode.DARK -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        ThemeMode.LIGHT -> MaterialTheme.colorScheme.primaryContainer
    }
    val activeTint = MaterialTheme.colorScheme.primary
    val inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.financeColors.cardBorder
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppDestination.entries.forEach { destination ->
                    val selected = destination == currentDestination
                    val indicatorFg = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        inactiveTint
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = MoneyTokens.MinTouchTarget)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(role = Role.Tab) { onSelectDestination(destination) }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(MoneyTokens.NavIndicatorWidth)
                                .height(MoneyTokens.NavIndicatorHeight)
                                .clip(CircleShape)
                                .background(if (selected) activeBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                                tint = indicatorFg,
                                modifier = Modifier.size(MoneyTokens.NavIconSize)
                            )
                        }
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = MoneyTokens.NavLabelSize
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) activeTint else inactiveTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
