package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.ReceiptAnalysisResult
import com.improvement.moneytracker.core.model.ReceiptLineItemDraft
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.math.BigDecimal
import java.math.RoundingMode

object ReceiptAnalysisParser {

    private val parserJson = Json { ignoreUnknownKeys = true }

    fun parse(rawText: String, source: AnalysisSource = AnalysisSource.GEMINI): ReceiptAnalysisResult {
        val jsonSlice = extractJsonObject(rawText)
            ?: return fallbackResult(
                rawText = rawText,
                source = source,
                error = "Could not parse AI receipt JSON. Please enter details manually."
            )

        val root = runCatching { parserJson.parseToJsonElement(jsonSlice) as? JsonObject }.getOrNull()
            ?: return fallbackResult(
                rawText = rawText,
                source = source,
                error = "Invalid AI receipt format. Please review and edit fields."
            )

        val lineItems = parseLineItems(root["line_items"] ?: root["items"])
        val rawMerchant = root.stringValue("merchant", "store", "vendor", "title")?.trim().orEmpty()
        val merchant = rawMerchant.ifEmpty {
            lineItems.firstOrNull()?.name ?: "Scanned Receipt"
        }

        val totalDecimal = root.decimalValue("total_amount", "total", "amount", "grand_total")
        val itemsSumMinor = lineItems.sumOf { it.amountMinor }
        val totalMinor = totalDecimal?.let { toMinorUnits(it) }?.coerceAtLeast(0L)
            ?: itemsSumMinor.coerceAtLeast(0L)

        val currency = root.stringValue("currency")?.trim()?.uppercase()
            ?.takeIf { it.isNotEmpty() } ?: DEFAULT_CURRENCY_CODE

        val dateIso = root.stringValue("date_iso", "date")?.trim()?.takeIf { it.isNotEmpty() }
        val suggestedCategory = root.stringValue("suggested_category", "category")?.trim().orEmpty()
        val confidenceNote = root.stringValue("confidence_note", "confidenceNote", "note")
            ?.trim()?.takeIf { it.isNotEmpty() }
            ?: "AI receipt scan — review merchant, category, and line items before saving."

        return ReceiptAnalysisResult(
            merchant = merchant,
            dateIso = dateIso,
            totalAmountMinor = totalMinor,
            currency = currency,
            suggestedCategoryName = suggestedCategory,
            lineItems = lineItems,
            confidenceNote = confidenceNote,
            source = source,
            errorMessage = null
        )
    }

    private fun parseLineItems(raw: kotlinx.serialization.json.JsonElement?): List<ReceiptLineItemDraft> {
        val arr = raw as? JsonArray ?: return emptyList()
        return arr.mapNotNull { entry ->
            val obj = entry as? JsonObject ?: return@mapNotNull null
            val name = obj.stringValue("name", "description", "item")?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            val qty = (obj.intValue("quantity", "qty") ?: 1).coerceAtLeast(1)
            val amt = obj.decimalValue("amount", "price", "total") ?: BigDecimal.ZERO
            val cat = obj.stringValue("suggested_category", "category")?.trim().orEmpty()
            ReceiptLineItemDraft(
                name = name,
                quantity = qty,
                amountMinor = toMinorUnits(amt).coerceAtLeast(0L),
                suggestedCategoryName = cat,
                isChecked = true
            )
        }
    }

    private fun toMinorUnits(value: BigDecimal): Long =
        value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val unfenced = fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim() ?: trimmed
        val start = unfenced.indexOf('{')
        val end = unfenced.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return unfenced.substring(start, end + 1)
    }

    private fun fallbackResult(
        rawText: String,
        source: AnalysisSource,
        error: String
    ): ReceiptAnalysisResult = ReceiptAnalysisResult(
        merchant = "",
        totalAmountMinor = 0L,
        confidenceNote = rawText.trim().take(120).ifEmpty { error },
        source = source,
        errorMessage = error
    )

    private fun JsonObject.stringValue(vararg keys: String): String? {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            if (el.isString) return el.contentOrNull
        }
        return null
    }

    private fun JsonObject.intValue(vararg keys: String): Int? {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            el.intOrNull?.let { return it }
            el.doubleOrNull?.let { return it.toInt() }
        }
        return null
    }

    private fun JsonObject.decimalValue(vararg keys: String): BigDecimal? {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            val raw = el.contentOrNull?.replace(",", "")?.trim().orEmpty()
            if (raw.isNotEmpty()) {
                runCatching { BigDecimal(raw) }.getOrNull()?.let { return it }
            }
        }
        return null
    }
}
