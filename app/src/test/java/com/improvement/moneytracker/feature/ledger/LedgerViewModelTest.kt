package com.improvement.moneytracker.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.RecurringFrequency
import com.improvement.moneytracker.core.model.RecurringRuleModel
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionSplitModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.data.repository.RecurringRuleRepository
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.ledger.ui.LedgerEffect
import com.improvement.moneytracker.feature.ledger.ui.LedgerUiEvent
import com.improvement.moneytracker.feature.ledger.ui.LedgerUiState
import com.improvement.moneytracker.feature.ledger.ui.LedgerViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore

    private lateinit var transactionRepository: TransactionRepository
    private lateinit var walletRepository: WalletRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var recurringRuleRepository: RecurringRuleRepository

    private lateinit var transactionsFlow: MutableStateFlow<List<TransactionModel>>

    private val currentMonth = YearMonth.of(2026, 12)
    private val prevMonth = currentMonth.minusMonths(1)
    private val decDay1 = currentMonth.atDay(1).toEpochDay()
    private val novDay15 = prevMonth.atDay(15).toEpochDay()

    private val workTag = TagModel(id = 1L, name = "Work")

    private val sampleTransactions = listOf(
        TransactionModel(
            id = 1L,
            type = TransactionType.EXPENSE,
            amountMinor = 25_000L,
            walletId = 1L,
            categoryId = 10L,
            epochDay = decDay1,
            timestampMillis = 2_000L,
            merchant = "GrabCar",
            receiptPhotoPath = "/receipts/grab.jpg",
            tags = listOf(workTag)
        ),
        TransactionModel(
            id = 2L,
            type = TransactionType.INCOME,
            amountMinor = 300_000L,
            walletId = 1L,
            categoryId = 20L,
            epochDay = decDay1,
            timestampMillis = 1_000L,
            merchant = "Client Retainer"
        ),
        TransactionModel(
            id = 3L,
            type = TransactionType.EXPENSE,
            amountMinor = 100_000L,
            walletId = 1L,
            categoryId = 10L,
            epochDay = decDay1,
            timestampMillis = 500L,
            merchant = "SM Supermarket",
            splits = listOf(
                TransactionSplitModel(id = 1L, transactionId = 3L, categoryId = 10L, amountMinor = 70_000L),
                TransactionSplitModel(id = 2L, transactionId = 3L, categoryId = 11L, amountMinor = 30_000L)
            )
        ),
        TransactionModel(
            id = 4L,
            type = TransactionType.EXPENSE,
            amountMinor = 50_000L,
            walletId = 1L,
            categoryId = 11L,
            epochDay = novDay15,
            timestampMillis = 300L,
            merchant = "November Dinner"
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
        transactionRepository = mockk(relaxed = true)
        walletRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        recurringRuleRepository = mockk(relaxed = true)

        transactionsFlow = MutableStateFlow(sampleTransactions)

        every { transactionRepository.observeTransactions() } returns transactionsFlow
        every { transactionRepository.observeAllCategories() } returns flowOf(
            listOf(
                CategoryModel(id = 10L, name = "Transport & Groceries", type = CategoryType.EXPENSE),
                CategoryModel(id = 11L, name = "Shopping", type = CategoryType.EXPENSE),
                CategoryModel(id = 20L, name = "Salary", type = CategoryType.INCOME)
            )
        )
        every { transactionRepository.observeTags() } returns flowOf(listOf(workTag))
        every { walletRepository.observeWalletsWithBalance() } returns flowOf(
            listOf(
                WalletWithBalance(
                    wallet = WalletModel(id = 1L, name = "GCash", type = WalletType.E_WALLET),
                    currentBalanceMinor = 500_000L
                )
            )
        )
        every { settingsRepository.settingsFlow } returns flowOf(MoneySettingsSnapshot())
        every { recurringRuleRepository.observeRecurringRules() } returns flowOf(
            listOf(
                RecurringRuleModel(
                    id = 1L,
                    title = "Meralco",
                    amountMinor = 245_000L,
                    walletId = 1L,
                    frequency = RecurringFrequency.MONTHLY,
                    nextRunEpochDay = decDay1
                )
            )
        )
        every { recurringRuleRepository.observePendingRecurringTransactions() } returns flowOf(
            listOf(sampleTransactions.first().copy(id = 99L, isPending = true))
        )
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    private fun createViewModel(): LedgerViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LedgerViewModel(
                    transactionRepository = transactionRepository,
                    walletRepository = walletRepository,
                    settingsRepository = settingsRepository,
                    recurringRuleRepository = recurringRuleRepository
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[LedgerViewModel::class.java]
    }

    private suspend fun ReceiveTurbine<LedgerUiState>.awaitSuccessMatching(
        predicate: (LedgerUiState.Success) -> Boolean
    ): LedgerUiState.Success {
        while (true) {
            val item = awaitItem()
            if (item is LedgerUiState.Success && predicate(item)) return item
        }
    }

    @Test
    fun monthStepper_switchesMonthAndUpdatesCashflowAndGroups() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectMonth(currentMonth)

        vm.uiState.test {
            val decState = awaitSuccessMatching { it.selectedMonth == currentMonth }
            assertEquals(3, decState.totalMatchingCount)
            assertEquals(300_000L, decState.monthlyCashflow.incomeMinor)
            assertEquals(125_000L, decState.monthlyCashflow.expenseMinor)
            assertEquals(175_000L, decState.monthlyCashflow.netCashflowMinor)

            vm.onEvent(LedgerUiEvent.PreviousMonth)
            val novState = awaitSuccessMatching { it.selectedMonth == prevMonth }
            assertEquals(1, novState.totalMatchingCount)
            assertEquals("November Dinner", novState.dayGroups.single().items.single().title)
            assertEquals(50_000L, novState.monthlyCashflow.expenseMinor)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun categoryFilter_matchesBothDirectAndSplitTransactions_andCanClear() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectMonth(currentMonth)

        vm.uiState.test {
            awaitSuccessMatching { it.selectedMonth == currentMonth }

            vm.selectCategoryFilter(11L)
            val filtered = awaitSuccessMatching { it.selectedCategoryId == 11L }
            assertEquals(1, filtered.totalMatchingCount)
            assertEquals("SM Supermarket", filtered.dayGroups.single().items.single().title)
            assertEquals("Shopping", filtered.selectedCategoryName)

            vm.onEvent(LedgerUiEvent.SelectCategoryFilter(null))
            val cleared = awaitSuccessMatching { it.selectedCategoryId == null }
            assertNull(cleared.selectedCategoryId)
            assertEquals(3, cleared.totalMatchingCount)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun typeTagReceiptAndSearchFilters_narrowResultsCorrectly() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectMonth(currentMonth)

        vm.uiState.test {
            awaitSuccessMatching { it.selectedMonth == currentMonth }

            vm.onEvent(LedgerUiEvent.SelectTypeFilter(TransactionType.INCOME))
            val incomeOnly = awaitSuccessMatching { it.selectedTypeFilter == TransactionType.INCOME }
            assertEquals(1, incomeOnly.totalMatchingCount)
            assertEquals("Client Retainer", incomeOnly.dayGroups.single().items.single().title)

            vm.onEvent(LedgerUiEvent.SelectTypeFilter(null))
            vm.onEvent(LedgerUiEvent.SelectTagFilter(workTag.id))
            vm.onEvent(LedgerUiEvent.ToggleHasReceipt)
            val tagAndReceipt = awaitSuccessMatching { it.selectedTagId == workTag.id && it.hasReceiptOnly }
            assertEquals(1, tagAndReceipt.totalMatchingCount)
            assertEquals("GrabCar", tagAndReceipt.dayGroups.single().items.single().title)

            vm.onEvent(LedgerUiEvent.ClearAllFilters)
            vm.onEvent(LedgerUiEvent.ToggleSearch)
            vm.onEvent(LedgerUiEvent.UpdateSearchQuery("Supermarket"))
            val searched = awaitSuccessMatching { it.searchQuery == "Supermarket" }
            assertEquals(1, searched.totalMatchingCount)
            assertEquals(3L, searched.dayGroups.single().items.single().transaction.id)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deleteAndUndoTransaction_emitsUndoEffectAndRestoresTransaction() = runTest(testDispatcher) {
        val targetTx = sampleTransactions.first()
        coEvery { transactionRepository.upsertTransaction(targetTx) } returns targetTx.id

        val vm = createViewModel()
        vm.selectMonth(currentMonth)

        vm.uiState.test {
            awaitSuccessMatching { it.selectedMonth == currentMonth }
            vm.effects.test {
                vm.onEvent(LedgerUiEvent.DeleteTransaction(targetTx))
                advanceUntilIdle()
                coVerify(exactly = 1) { transactionRepository.deleteTransaction(targetTx.id) }

                val effect = awaitItem() as LedgerEffect.ShowMessage
                assertTrue(effect.message.contains("GrabCar"))
                assertEquals(targetTx.id, effect.undoTransactionId)

                vm.undoDelete(targetTx.id)
                advanceUntilIdle()
                coVerify(exactly = 1) { transactionRepository.upsertTransaction(targetTx) }
                val restoreEffect = awaitItem() as LedgerEffect.ShowMessage
                assertEquals("Restored transaction", restoreEffect.message)

                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun recurringRulesSummary_reflectsCountsAndEmitsOpenRecurringRulesEffect() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.selectMonth(currentMonth)

        vm.uiState.test {
            val state = awaitSuccessMatching { it.selectedMonth == currentMonth }
            assertEquals(1, state.recurringRulesCount)
            assertEquals(1, state.pendingRecurringCount)

            vm.effects.test {
                vm.onEvent(LedgerUiEvent.OpenRecurringRules)
                assertEquals(LedgerEffect.OpenRecurringRules, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
