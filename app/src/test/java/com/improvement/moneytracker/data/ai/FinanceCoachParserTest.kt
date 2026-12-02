package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.model.AnalysisSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceCoachParserTest {

    @Test
    fun `parses valid DeepSeek finance coach JSON`() {
        val raw = """
            ```json
            {
              "headline": "Dining up 15% vs last cycle",
              "summary": "You have ₱780/day left across 8 days. Trimming coffee runs keeps your savings rate above 25%.",
              "highlights": ["Savings rate: 26%", "2 bills due soon"],
              "suggestions": [
                {
                  "title": "Coffee & Merienda",
                  "action_badge": "Save ₱600/wk",
                  "detail": "Brew at home 3 days this week to stay under your cap."
                }
              ]
            }
            ```
        """.trimIndent()

        val insight = FinanceCoachParser.parse(raw, AnalysisSource.DEEPSEEK)

        assertNotNull(insight)
        assertEquals(AnalysisSource.DEEPSEEK, insight!!.source)
        assertEquals("Dining up 15% vs last cycle", insight.headline)
        assertEquals(2, insight.highlights.size)
        assertEquals(1, insight.suggestions.size)
        assertEquals("Save ₱600/wk", insight.suggestions.first().actionBadge)
    }

    @Test
    fun `returns null when coach payload has no JSON object`() {
        assertNull(FinanceCoachParser.parse("Sorry, cannot assist right now."))
    }
}
