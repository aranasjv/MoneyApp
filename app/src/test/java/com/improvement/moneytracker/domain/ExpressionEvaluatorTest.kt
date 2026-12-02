package com.improvement.moneytracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpressionEvaluatorTest {

    @Test
    fun `evaluates addition and subtraction with decimals into minor units`() {
        assertEquals(23_050L, ExpressionEvaluator.evaluateToMinorOrNull("145+85.50"))
        assertEquals(21_050L, ExpressionEvaluator.evaluateToMinorOrNull("145 + 85.50 - 20"))
        assertEquals(9_999L, ExpressionEvaluator.evaluateToMinorOrNull("99.99"))
    }

    @Test
    fun `handles trailing operator gracefully and formats minor units`() {
        assertEquals(14_500L, ExpressionEvaluator.evaluateToMinorOrNull("145+"))
        assertEquals(0L, ExpressionEvaluator.evaluatePositiveMinorOrZero("10-50"))
        assertEquals("145", ExpressionEvaluator.formatMinorAsInput(14_500L))
        assertEquals("145.50", ExpressionEvaluator.formatMinorAsInput(14_550L))
    }

    @Test
    fun `rejects invalid expressions`() {
        assertNull(ExpressionEvaluator.evaluateToMinorOrNull(""))
        assertNull(ExpressionEvaluator.evaluateToMinorOrNull("12..3"))
        assertNull(ExpressionEvaluator.evaluateToMinorOrNull("12++3"))
        assertNull(ExpressionEvaluator.evaluateToMinorOrNull("abc"))
    }
}
