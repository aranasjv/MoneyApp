package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.model.AnalysisSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptAnalysisParserTest {

    @Test
    fun `parses markdown-fenced receipt JSON with line items and minor units`() {
        val raw = """
            ```json
            {
              "merchant": "SM Supermarket Makati",
              "date_iso": "2026-12-01",
              "total_amount": "1,245.50",
              "currency": "php",
              "suggested_category": "Groceries",
              "line_items": [
                {
                  "name": "Jasmine Rice 5kg",
                  "quantity": 1,
                  "amount": 285.00,
                  "suggested_category": "Groceries"
                },
                {
                  "name": "Dishwashing Liquid",
                  "quantity": 2,
                  "amount": 960.50,
                  "suggested_category": "Shopping & Lifestyle"
                }
              ],
              "confidence_note": "Clear thermal print"
            }
            ```
        """.trimIndent()

        val result = ReceiptAnalysisParser.parse(raw, AnalysisSource.GEMINI)

        assertNull(result.errorMessage)
        assertEquals(AnalysisSource.GEMINI, result.source)
        assertEquals("SM Supermarket Makati", result.merchant)
        assertEquals("2026-12-01", result.dateIso)
        assertEquals(124_550L, result.totalAmountMinor)
        assertEquals("PHP", result.currency)
        assertEquals("Groceries", result.suggestedCategoryName)
        assertEquals(2, result.lineItems.size)
        assertEquals(28_500L, result.lineItems[0].amountMinor)
        assertEquals(2, result.lineItems[1].quantity)
        assertEquals(96_050L, result.lineItems[1].amountMinor)
    }

    @Test
    fun `falls back cleanly on malformed JSON`() {
        val result = ReceiptAnalysisParser.parse("not valid json at all", AnalysisSource.DEEPSEEK)

        assertNotNull(result.errorMessage)
        assertEquals(0L, result.totalAmountMinor)
        assertEquals(AnalysisSource.DEEPSEEK, result.source)
    }
}
