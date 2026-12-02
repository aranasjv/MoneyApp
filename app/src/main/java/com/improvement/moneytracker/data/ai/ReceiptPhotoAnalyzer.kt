package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.AiProvider
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.ReceiptAnalysisResult
import com.improvement.moneytracker.core.model.ReceiptLineItemDraft
import com.improvement.moneytracker.core.network.DeepSeekCoachClient
import com.improvement.moneytracker.core.network.GeminiVisionClient
import com.improvement.moneytracker.data.media.ReceiptPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiptPhotoAnalyzer @Inject constructor(
    private val photoStorage: ReceiptPhotoStorage,
    private val settingsDataStore: MoneySettingsDataStore,
    private val geminiVisionClient: GeminiVisionClient,
    private val deepSeekCoachClient: DeepSeekCoachClient
) {
    suspend fun analyzeReceiptPhoto(photoPath: String): ReceiptAnalysisResult = withContext(Dispatchers.IO) {
        val jpegBytes = photoStorage.readAsJpegBytes(photoPath)
            ?: return@withContext manualFallback(
                "Could not read receipt photo from storage. Please enter details manually."
            )

        val settings = settingsDataStore.getSnapshotOnce()
        val geminiKey = settingsDataStore.getGeminiApiKey().trim()
        val deepseekKey = settingsDataStore.getDeepseekApiKey().trim()

        when (settings.aiProvider) {
            AiProvider.GEMINI -> {
                if (geminiKey.isEmpty()) return@withContext demoReceiptResult(settings.currencyCode)
                callGemini(jpegBytes, geminiKey, settings.geminiModel)
            }
            AiProvider.DEEPSEEK -> {
                if (deepseekKey.isEmpty()) return@withContext demoReceiptResult(settings.currencyCode)
                callDeepSeek(jpegBytes, deepseekKey, settings.deepseekModel)
            }
            AiProvider.HYBRID -> {
                when {
                    geminiKey.isNotEmpty() -> callGemini(jpegBytes, geminiKey, settings.geminiModel)
                    deepseekKey.isNotEmpty() -> callDeepSeek(jpegBytes, deepseekKey, settings.deepseekModel)
                    else -> demoReceiptResult(settings.currencyCode)
                }
            }
        }
    }

    private suspend fun callGemini(
        jpegBytes: ByteArray,
        apiKey: String,
        model: String
    ): ReceiptAnalysisResult {
        val result = geminiVisionClient.analyzeReceiptImage(
            jpegBytes = jpegBytes,
            prompt = RECEIPT_VISION_PROMPT,
            apiKey = apiKey,
            preferredModel = model
        )
        return result.fold(
            onSuccess = { text -> ReceiptAnalysisParser.parse(text, AnalysisSource.GEMINI) },
            onFailure = { err ->
                manualFallback("${err.message ?: "Gemini receipt scan unavailable."} Edit and save manually.")
            }
        )
    }

    private suspend fun callDeepSeek(
        jpegBytes: ByteArray,
        apiKey: String,
        model: String
    ): ReceiptAnalysisResult {
        val result = deepSeekCoachClient.analyzeVisionImage(
            jpegBytes = jpegBytes,
            prompt = RECEIPT_VISION_PROMPT,
            apiKey = apiKey,
            preferredModel = model
        )
        return result.fold(
            onSuccess = { text -> ReceiptAnalysisParser.parse(text, AnalysisSource.DEEPSEEK) },
            onFailure = { err ->
                manualFallback("${err.message ?: "DeepSeek receipt scan unavailable."} Edit and save manually.")
            }
        )
    }

    private fun demoReceiptResult(currencyCode: String): ReceiptAnalysisResult = ReceiptAnalysisResult(
        merchant = "SM Supermarket (Demo)",
        totalAmountMinor = 148_500L,
        currency = currencyCode.ifBlank { DEFAULT_CURRENCY_CODE },
        suggestedCategoryName = "Groceries",
        lineItems = listOf(
            ReceiptLineItemDraft("Fresh Chicken Breast 1kg", 1, 32_000L, "Groceries", true),
            ReceiptLineItemDraft("Jasmine Rice 5kg", 1, 28_500L, "Groceries", true),
            ReceiptLineItemDraft("Dishwashing Liquid & Tissue", 2, 24_000L, "Shopping & Lifestyle", true),
            ReceiptLineItemDraft("Eggs, Milk & Produce", 1, 64_000L, "Groceries", true)
        ),
        confidenceNote = "Demo scan — add a Gemini or DeepSeek API key in Settings for live AI receipt parsing.",
        source = AnalysisSource.DEMO,
        errorMessage = null
    )

    private fun manualFallback(message: String): ReceiptAnalysisResult = ReceiptAnalysisResult(
        merchant = "",
        totalAmountMinor = 0L,
        confidenceNote = message,
        source = AnalysisSource.MANUAL,
        errorMessage = message
    )

    companion object {
        private val RECEIPT_VISION_PROMPT = """
            Extract structured expense data from this receipt photo.
            Return ONLY valid JSON with this exact shape:
            {
              "merchant": "store or merchant name",
              "date_iso": "YYYY-MM-DD",
              "total_amount": 1245.50,
              "currency": "PHP",
              "suggested_category": "Groceries",
              "line_items": [
                {
                  "name": "item name",
                  "quantity": 1,
                  "amount": 320.00,
                  "suggested_category": "Groceries"
                }
              ],
              "confidence_note": "short note on legibility or tax/service charge"
            }
        """.trimIndent()
    }
}
