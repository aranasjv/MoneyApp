package com.improvement.moneytracker.data.repository

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.InsightsRange
import com.improvement.moneytracker.core.model.NetWorthSnapshotModel
import com.improvement.moneytracker.core.model.PayCycleMode
import com.improvement.moneytracker.data.ai.FinanceCoachAnalyzer
import com.improvement.moneytracker.data.local.NetWorthSnapshotDao
import com.improvement.moneytracker.data.local.NetWorthSnapshotEntity
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.CashflowAggregator
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.DailyCalendarSpend
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.LocalFinanceCoachAnalyzer
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.MonthlyTrendPoint
import com.improvement.moneytracker.domain.NetWorthCalculator
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendCalculator
import com.improvement.moneytracker.domain.SafeToSpendSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

interface InsightsRepository {
    fun observeSafeToSpendSummary(): Flow<SafeToSpendSummary>
    fun observeMonthlyCashflow(cycleKey: String? = null): Flow<MonthlyCashflowSummary>
    fun observeNetWorthSummary(): Flow<NetWorthSummary>
    fun observeNetWorthHistory(): Flow<List<NetWorthSnapshotModel>>
    fun observeCategoryBreakdown(range: InsightsRange): Flow<List<CategorySpendSummary>>
    fun observeMonthOverMonthComparison(): Flow<MonthOverMonthComparison>
    fun observeDailyCalendarSpends(month: YearMonth): Flow<Map<Long, DailyCalendarSpend>>
    fun observeMonthlyTrends(monthCount: Int = 6): Flow<List<MonthlyTrendPoint>>
    fun observeLocalCoachInsight(): Flow<FinanceCoachInsight>
    suspend fun generateAiCoachInsight(): FinanceCoachInsight
    suspend fun recordTodayNetWorthSnapshot()
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class InsightsRepositoryImpl @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val budgetBillRepository: BudgetBillRepository,
    private val netWorthSnapshotDao: NetWorthSnapshotDao,
    private val financeCoachAnalyzer: FinanceCoachAnalyzer,
    private val settingsDataStore: MoneySettingsDataStore
) : InsightsRepository {

    override fun observeSafeToSpendSummary(): Flow<SafeToSpendSummary> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val today = CalendarUtils.todayEpochDay()
            val cycleKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                todayEpochDay = today,
                payCycleMode = settings.payCycleMode
            )
            val cycleRange = CalendarUtils.cycleDateRange(
                cycleKey = cycleKey,
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            combine(
                transactionRepository.observeTransactions(),
                walletRepository.observeWalletsWithBalance(),
                budgetBillRepository.observeBudgetsForCurrentCycle(),
                budgetBillRepository.observeBillsWithStatus()
            ) { transactions, wallets, budgets, bills ->
                val overallBudget = budgets.firstOrNull { it.categoryId == null }
                SafeToSpendCalculator.calculate(
                    transactions = transactions,
                    wallets = wallets,
                    overallBudget = overallBudget,
                    bills = bills,
                    cycleRange = cycleRange,
                    todayEpochDay = today
                )
            }
        }

    override fun observeMonthlyCashflow(cycleKey: String?): Flow<MonthlyCashflowSummary> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val targetKey = cycleKey ?: CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            val range = CalendarUtils.cycleDateRange(
                cycleKey = targetKey,
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            transactionRepository.observeTransactions().map { transactions ->
                CashflowAggregator.summarizeCycle(
                    cycleKey = targetKey,
                    transactions = transactions,
                    cycleRange = range
                )
            }
        }

    override fun observeNetWorthSummary(): Flow<NetWorthSummary> =
        walletRepository.observeWalletsWithBalance().map { wallets ->
            NetWorthCalculator.calculate(wallets)
        }

    override fun observeNetWorthHistory(): Flow<List<NetWorthSnapshotModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            combine(
                netWorthSnapshotDao.observeSnapshotsByLedger(ledgerId),
                observeNetWorthSummary()
            ) { entities, currentSummary ->
                val today = CalendarUtils.todayEpochDay()
                val liveToday = NetWorthSnapshotModel(
                    epochDay = today,
                    ledgerId = ledgerId,
                    assetsMinor = currentSummary.assetsMinor,
                    liabilitiesMinor = currentSummary.liabilitiesMinor,
                    netWorthMinor = currentSummary.netWorthMinor
                )
                val stored = entities.map { it.toModel() }.filter { it.epochDay < today }
                (stored + liveToday).sortedBy { it.epochDay }
            }
        }

    override fun observeCategoryBreakdown(range: InsightsRange): Flow<List<CategorySpendSummary>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val dateRange = resolveDateRange(
                range = range,
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            combine(
                transactionRepository.observeTransactions(),
                transactionRepository.observeAllCategories()
            ) { transactions, categories ->
                CashflowAggregator.categoryBreakdown(
                    transactions = transactions,
                    categories = categories,
                    dateRange = dateRange
                )
            }
        }

    override fun observeMonthOverMonthComparison(): Flow<MonthOverMonthComparison> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val currentKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            transactionRepository.observeTransactions().map { transactions ->
                CashflowAggregator.monthOverMonthComparison(
                    transactions = transactions,
                    currentCycleKey = currentKey,
                    cycleStartDay = settings.budgetCycleStartDay,
                    payCycleMode = settings.payCycleMode
                )
            }
        }

    override fun observeDailyCalendarSpends(month: YearMonth): Flow<Map<Long, DailyCalendarSpend>> =
        combine(
            transactionRepository.observeTransactions(),
            observeSafeToSpendSummary()
        ) { transactions, safeToSpend ->
            CashflowAggregator.buildDailyCalendarSpends(
                month = month,
                transactions = transactions,
                dailyAllowanceMinor = safeToSpend.dailyAllowanceMinor
            )
        }

    override fun observeMonthlyTrends(monthCount: Int): Flow<List<MonthlyTrendPoint>> =
        settingsDataStore.settingsFlow.flatMapLatest { settings ->
            val currentKey = CalendarUtils.currentCycleKey(
                cycleStartDay = settings.budgetCycleStartDay,
                payCycleMode = settings.payCycleMode
            )
            combine(
                transactionRepository.observeTransactions(),
                walletRepository.observeWalletsWithBalance()
            ) { transactions, wallets ->
                CashflowAggregator.buildMonthlyTrends(
                    transactions = transactions,
                    wallets = wallets,
                    currentCycleKey = currentKey,
                    cycleStartDay = settings.budgetCycleStartDay,
                    monthCount = monthCount,
                    payCycleMode = settings.payCycleMode
                )
            }
        }

    override fun observeLocalCoachInsight(): Flow<FinanceCoachInsight> =
        combine(
            observeSafeToSpendSummary(),
            observeMonthlyCashflow(),
            observeMonthOverMonthComparison(),
            observeCategoryBreakdown(InsightsRange.THIS_MONTH),
            budgetBillRepository.observeBudgetProgressForCurrentCycle()
        ) { safeToSpend, cashflow, mom, categories, budgets ->
            CoachBundlePart(safeToSpend, cashflow, mom, categories, budgets)
        }.combine(
            combine(
                budgetBillRepository.observeBillsWithStatus(),
                observeNetWorthSummary(),
                settingsDataStore.settingsFlow
            ) { bills, netWorth, settings ->
                Triple(bills, netWorth, settings)
            }
        ) { part, (bills, netWorth, settings) ->
            val symbol = if (settings.currencyCode == "PHP") "₱" else "${settings.currencyCode} "
            LocalFinanceCoachAnalyzer.analyze(
                safeToSpend = part.safeToSpend,
                cashflow = part.cashflow,
                momComparison = part.mom,
                categoryBreakdown = part.categories,
                budgetProgress = part.budgets,
                bills = bills,
                netWorth = netWorth,
                currencySymbol = symbol
            )
        }

    override suspend fun generateAiCoachInsight(): FinanceCoachInsight = withContext(Dispatchers.IO) {
        val safeToSpend = observeSafeToSpendSummary().first()
        val cashflow = observeMonthlyCashflow().first()
        val mom = observeMonthOverMonthComparison().first()
        val categories = observeCategoryBreakdown(InsightsRange.THIS_MONTH).first()
        val budgets = budgetBillRepository.observeBudgetProgressForCurrentCycle().first()
        val bills = budgetBillRepository.observeBillsWithStatus().first()
        val netWorth = observeNetWorthSummary().first()

        financeCoachAnalyzer.generateInsight(
            safeToSpend = safeToSpend,
            cashflow = cashflow,
            momComparison = mom,
            categoryBreakdown = categories,
            budgetProgress = budgets,
            bills = bills,
            netWorth = netWorth
        )
    }

    override suspend fun recordTodayNetWorthSnapshot() = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val summary = observeNetWorthSummary().first()
        netWorthSnapshotDao.upsertSnapshot(
            NetWorthSnapshotEntity(
                epochDay = CalendarUtils.todayEpochDay(),
                ledgerId = settings.activeLedgerId,
                assetsMinor = summary.assetsMinor,
                liabilitiesMinor = summary.liabilitiesMinor,
                netWorthMinor = summary.netWorthMinor
            )
        )
    }

    private data class CoachBundlePart(
        val safeToSpend: SafeToSpendSummary,
        val cashflow: MonthlyCashflowSummary,
        val mom: MonthOverMonthComparison,
        val categories: List<CategorySpendSummary>,
        val budgets: List<CategoryBudgetProgress>
    )

    private fun resolveDateRange(
        range: InsightsRange,
        cycleStartDay: Int,
        payCycleMode: PayCycleMode
    ): LongRange {
        val today = CalendarUtils.todayEpochDay()
        val currentKey = CalendarUtils.currentCycleKey(cycleStartDay, today, payCycleMode)
        val currentRange = CalendarUtils.cycleDateRange(currentKey, cycleStartDay, payCycleMode)
        return when (range) {
            InsightsRange.THIS_MONTH -> currentRange
            InsightsRange.LAST_MONTH -> {
                val prevKey = CalendarUtils.previousCycleKey(currentKey, payCycleMode)
                CalendarUtils.cycleDateRange(prevKey, cycleStartDay, payCycleMode)
            }
            InsightsRange.THREE_MONTHS -> {
                var key = currentKey
                val steps = if (payCycleMode == PayCycleMode.SEMI_MONTHLY) 5 else 2
                repeat(steps) { key = CalendarUtils.previousCycleKey(key, payCycleMode) }
                val start = CalendarUtils.cycleDateRange(key, cycleStartDay, payCycleMode).first
                start..currentRange.last
            }
            InsightsRange.SIX_MONTHS -> {
                var key = currentKey
                val steps = if (payCycleMode == PayCycleMode.SEMI_MONTHLY) 11 else 5
                repeat(steps) { key = CalendarUtils.previousCycleKey(key, payCycleMode) }
                val start = CalendarUtils.cycleDateRange(key, cycleStartDay, payCycleMode).first
                start..currentRange.last
            }
            InsightsRange.YTD -> {
                val jan1 = LocalDate.ofEpochDay(today).withDayOfYear(1).toEpochDay()
                jan1..today
            }
        }
    }
}
