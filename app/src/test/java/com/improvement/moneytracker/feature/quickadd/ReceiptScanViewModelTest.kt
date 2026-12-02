package com.improvement.moneytracker.feature.quickadd

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.improvement.moneytracker.core.datastore.MoneySettingsSnapshot
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.core.model.ReceiptAnalysisResult
import com.improvement.moneytracker.core.model.ReceiptLineItemDraft
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType
import com.improvement.moneytracker.data.repository.SettingsRepository
import com.improvement.moneytracker.data.repository.TransactionRepository
import com.improvement.moneytracker.data.repository.WalletRepository
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.feature.quickadd.ui.ReceiptScanEffect
import com.improvement.moneytracker.feature.quickadd.ui.ReceiptScanUiEvent
import com.improvement.moneytracker.feature.quickadd.ui.ReceiptScanUiState
import com.improvement.moneytracker.feature.quickadd.ui.ReceiptScanViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScanViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModelStore: ViewModelStore

    private lateinit var transactionRepository: TransactionRepository
    private lateinit var walletRepository: WalletRepository
    private lateinit var settingsRepository: SettingsRepository

    private val groceriesCat = CategoryModel(id = 1L, name = "Groceries", type = CategoryType.EXPENSE)
    private val shoppingCat = CategoryModel(id = 2L, name = "Shopping & Lifestyle", type = CategoryType.EXPENSE)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModelStore = ViewModelStore()
        transactionRepository = mockk(relaxed = true)
        walletRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        every { walletRepository.observeWalletsWithBalance() } returns flowOf(
            listOf(
                WalletWithBalance(
                    wallet = WalletModel(id = 10L, name = "GCash", type = WalletType.E_WALLET),
                    currentBalanceMinor = 500_000L
                )
            )
        )
        every { transactionRepository.observeCategories() } returns flowOf(listOf(groceriesCat, shoppingCat))
        every { settingsRepository.settingsFlow } returns flowOf(MoneySettingsSnapshot())
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ReceiptScanViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReceiptScanViewModel(
                    transactionRepository = transactionRepository,
                    walletRepository = walletRepository,
                    settingsRepository = settingsRepository
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[ReceiptScanViewModel::class.java]
    }

    private suspend fun ReceiveTurbine<ReceiptScanUiState>.awaitSuccessMatching(
        predicate: (ReceiptScanUiState.Success) -> Boolean
    ): ReceiptScanUiState.Success {
        while (true) {
            val item = awaitItem()
            if (item is ReceiptScanUiState.Success && predicate(item)) return item
        }
    }

    @Test
    fun galleryPick_analyzesReceipt_togglesLineItem_cyclesCategory_andSavesSplitExpense() =
        runTest(testDispatcher) {
            val mockUri = mockk<Uri>(relaxed = true)
            coEvery { transactionRepository.persistReceiptPhoto(mockUri) } returns "/files/receipt_1.jpg"
            coEvery { transactionRepository.analyzeReceiptPhoto("/files/receipt_1.jpg") } returns ReceiptAnalysisResult(
                merchant = "SM Supermarket",
                dateIso = "2026-12-01",
                totalAmountMinor = 70_000L,
                suggestedCategoryName = "Groceries",
                lineItems = listOf(
                    ReceiptLineItemDraft("Rice 5kg", 1, 30_000L, "Groceries", true),
                    ReceiptLineItemDraft("Soap", 1, 20_000L, "Shopping & Lifestyle", true),
                    ReceiptLineItemDraft("Chicken", 1, 20_000L, "Groceries", true)
                ),
                source = AnalysisSource.GEMINI
            )
            val savedTxSlot = slot<TransactionModel>()
            coEvery { transactionRepository.upsertTransaction(capture(savedTxSlot)) } returns 99L

            val vm = createViewModel()
            vm.uiState.test {
                awaitSuccessMatching { it.wallets.isNotEmpty() }

                vm.onGalleryPicked(mockUri)
                val analyzed = awaitSuccessMatching { it.lineItems.size == 3 && !it.isAnalyzing }
                assertEquals("SM Supermarket", analyzed.merchant)
                assertEquals(70_000L, analyzed.evaluatedTotalMinor)
                assertEquals(groceriesCat.id, analyzed.lineItems[0].categoryId)
                assertEquals(shoppingCat.id, analyzed.lineItems[1].categoryId)

                // Uncheck "Soap" (200) -> total updates dynamically to 500 (50_000)
                vm.onEvent(ReceiptScanUiEvent.ToggleLineItem(1))
                val unchecked = awaitSuccessMatching { it.evaluatedTotalMinor == 50_000L }
                assertEquals("500", unchecked.totalText)

                // Cycle item 2 category from Groceries -> Shopping & Lifestyle
                vm.onEvent(ReceiptScanUiEvent.CycleItemCategory(2))
                val cycled = awaitSuccessMatching { it.lineItems[2].categoryId == shoppingCat.id }
                assertEquals("Shopping & Lifestyle", cycled.lineItems[2].categoryName)

                vm.effects.test {
                    vm.onEvent(ReceiptScanUiEvent.SaveSplitExpense)
                    advanceUntilIdle()

                    val effect = awaitItem()
                    assertTrue(effect is ReceiptScanEffect.Saved)
                    val savedTx = savedTxSlot.captured
                    assertEquals(50_000L, savedTx.amountMinor)
                    assertEquals("/files/receipt_1.jpg", savedTx.receiptPhotoPath)
                    assertEquals(2, savedTx.splits.size)
                    assertEquals(50_000L, savedTx.splits.sumOf { it.amountMinor })
                    assertEquals(groceriesCat.id, savedTx.splits[0].categoryId)
                    assertEquals(shoppingCat.id, savedTx.splits[1].categoryId)
                    cancelAndIgnoreRemainingEvents()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun cancelAfterPhotoCapture_cleansUpOrphanReceiptPhoto() = runTest(testDispatcher) {
        val mockUri = mockk<Uri>(relaxed = true)
        coEvery { transactionRepository.persistReceiptPhoto(mockUri) } returns "/files/orphan.jpg"
        coEvery { transactionRepository.analyzeReceiptPhoto("/files/orphan.jpg") } returns ReceiptAnalysisResult(
            merchant = "Demo",
            totalAmountMinor = 10_000L,
            source = AnalysisSource.DEMO
        )

        val vm = createViewModel()
        vm.uiState.test {
            awaitSuccessMatching { it.wallets.isNotEmpty() }
            vm.onPhotoCaptured(mockUri)
            awaitSuccessMatching { it.photoPath == "/files/orphan.jpg" && !it.isAnalyzing }

            vm.onEvent(ReceiptScanUiEvent.Cancel)
            advanceUntilIdle()
            coVerify(exactly = 1) { transactionRepository.deleteOrphanReceiptPhoto("/files/orphan.jpg") }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
