package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.core.network.DeepSeekCoachClient
import com.improvement.moneytracker.core.network.GeminiVisionClient
import com.improvement.moneytracker.domain.BillWithComputedStatus
import com.improvement.moneytracker.domain.CategoryBudgetProgress
import com.improvement.moneytracker.domain.CategorySpendSummary
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.LocalFinanceCoachAnalyzer
import com.improvement.moneytracker.domain.MonthOverMonthComparison
import com.improvement.moneytracker.domain.MonthlyCashflowSummary
import com.improvement.moneytracker.domain.NetWorthSummary
import com.improvement.moneytracker.domain.SafeToSpendSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FinanceCoachAnalyzer @Inject constructor(
    private val settingsDataStore: MoneySettingsDataStore,
    private val deepSeekCoachClient: DeepSeekCoachClient,
    private val geminiVisionClient: GeminiVisionClient
) {
    suspend fun generateInsight(
        safeToSpend: SafeToSpendSummary,
        cashflow: MonthlyCashflowSummary,
        momComparison: MonthOverMonthComparison,
        categoryBreakdown: List<CategorySpendSummary>,
        budgetProgress: List<CategoryBudgetProgress>,
        bills: List<BillWithComputedStatus>,
        netWorth: NetWorthSummary
    ): FinanceCoachInsight = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val symbol = if (settings.currencyCode == "PHP") "₱" else "${settings.currencyCode} "

        fun localFallback(note: String): FinanceCoachInsight = LocalFinanceCoachAnalyzer.analyze(
            safeToSpend = safeToSpend,
            cashflow = cashflow,
            momComparison = momComparison,
            categoryBreakdown = categoryBreakdown,
            budgetProgress = budgetProgress,
            bills = bills,
            netWorth = netWorth,
            currencySymbol = symbol,
            errorNote = note
        )

        val deepseekKey = settingsDataStore.getDeepseekApiKey().trim()
        val geminiKey = settingsDataStore.getGeminiApiKey().trim()

        val prompt = buildAnonymizedPrompt(
            currencyCode = settings.currencyCode,
            safeToSpend = safeToSpend,
            cashflow = cashflow,
            momComparison = momComparison,
            categoryBreakdown = categoryBreakdown,
            budgetProgress = budgetProgress,
            bills = bills,
            netWorth = netWorth
        )

        val useGemini = settings.aiProvider == AiProvider.GEMINI ||
            (settings.aiProvider == AiProvider.HYBRID && deepseekKey.isEmpty() && geminiKey.isNotEmpty())

        if (useGemini) {
            if (geminiKey.isEmpty()) {
                return@withContext localFallback(
                    "Smart Local Coach active — add a Gemini or DeepSeek API key in Settings for AI coaching."
                )
            }
            val res = geminiVisionClient.generateTextJson(prompt, geminiKey, settings.geminiModel)
            val parsed = res.getOrNull()?.let { FinanceCoachParser.parse(it, AnalysisSource.GEMINI) }
            return@withContext parsed ?: localFallback(
                res.exceptionOrNull()?.message ?: "Gemini Coach unavailable — showing Smart Local Coach."
            )
        }

        if (deepseekKey.isEmpty()) {
            return@withContext localFallback(
                "Smart Local Coach active — add a DeepSeek or Gemini API key in Settings for AI coaching."
            )
        }

        val res = deepSeekCoachClient.generateChatJson(prompt, deepseekKey, settings.deepseekModel)
        val parsed = res.getOrNull()?.let { FinanceCoachParser.parse(it, AnalysisSource.DEEPSEEK) }
        parsed ?: localFallback(
            res.exceptionOrNull()?.message ?: "DeepSeek Coach unavailable — showing Smart Local Coach."
        )
    }

    /**
     * Builds an anonymized aggregate prompt containing only category totals, percentages,
     * cashflow ratios, and upcoming bill counts — never raw merchants, notes, or account details.
     */
    private fun buildAnonymizedPrompt(
        currencyCode: String,
        safeToSpend: SafeToSpendSummary,
        cashflow: MonthlyCashflowSummary,
        momComparison: MonthOverMonthComparison,
        categoryBreakdown: List<CategorySpendSummary>,
        budgetProgress: List<CategoryBudgetProgress>,
        bills: List<BillWithComputedStatus>,
        netWorth: NetWorthSummary
    ): String {
        val topCategories = categoryBreakdown.take(5).joinToString("\n") { cat ->
            "- ${cat.categoryName}: ${formatMajor(cat.spentMinor)} $currencyCode (${(cat.percentage * 100).toInt()}%)"
        }.ifBlank { "No expenses logged yet." }

        val budgetLines = budgetProgress
            .filter { it.budget.categoryId != null }
            .take(6)
            .joinToString("\n") { b ->
                "- ${b.title}: ${formatMajor(b.spentMinor)} / ${formatMajor(b.effectiveLimitMinor)} $currencyCode (${(b.progressRatio * 100).toInt()}%)"
            }.ifBlank { "No category caps configured." }

        val unpaidBills = bills.filter { it.bill.isActive && it.status != BillStatus.PAID }
        val unpaidBillsTotal = unpaidBills.sumOf { it.bill.amountMinor }

        return """
            You are a concise, practical personal finance coach inside an offline-first Android budget app.
            Analyze the user's anonymized cashflow and category budget pace, then provide clear, encouraging recommendations.

            AGGREGATE SNAPSHOT ($currencyCode):
            - Daily Safe-to-Spend: ${formatMajor(safeToSpend.dailyAllowanceMinor)} (${safeToSpend.remainingDaysInCycle} days left in cycle)
            - Today's Spend: ${formatMajor(safeToSpend.todaySpendMinor)} (Status: ${safeToSpend.status.label})
            - Cycle Income: ${formatMajor(cashflow.incomeMinor)}, Expense: ${formatMajor(cashflow.expenseMinor)}, Savings Rate: ${cashflow.savingsRatePct}%
            - Spend vs Previous Cycle: ${momComparison.deltaPct?.let { "${it.toInt()}%" } ?: "N/A"}
            - Unpaid Active Bills: ${unpaidBills.size} totaling ${formatMajor(unpaidBillsTotal)}
            - Liquid Cash: ${formatMajor(netWorth.liquidCashMinor)}, Net Worth: ${formatMajor(netWorth.netWorthMinor)}

            TOP SPENDING CATEGORIES:
            $topCategories

            CATEGORY BUDGET UTILIZATION:
            $budgetLines

            Return ONLY valid JSON with this exact shape:
            {
              "headline": "short 5-8 word punchy headline",
              "summary": "2 concise sentences summarizing cashflow pace and top spending focus",
              "highlights": ["short pill 1", "short pill 2", "short pill 3"],
              "suggestions": [
                {
                  "title": "short focus area",
                  "action_badge": "Save 500/wk",
                  "detail": "1 short actionable sentence"
                }
              ]
            }
        """.trimIndent()
    }

    private fun formatMajor(minor: Long): String = "%.2f".format(minor / 100.0)
}
