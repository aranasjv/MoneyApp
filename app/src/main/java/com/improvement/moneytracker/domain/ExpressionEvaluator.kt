package com.improvement.moneytracker.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Safe + / - arithmetic expression evaluator for the Quick-Add transaction keypad.
 * Converts valid expressions such as "145+85.50-20" into integer minor units (centavos).
 */
object ExpressionEvaluator {

    private const val MAX_MINOR_VALUE = 999_999_999_99L // ~₱999M safety cap

    fun evaluateToMinorOrNull(expression: String): Long? {
        val cleaned = expression.replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return null

        val terms = ArrayList<Pair<Int, String>>()
        var sign = 1
        var index = 0

        if (cleaned[0] == '+') {
            index = 1
        } else if (cleaned[0] == '-') {
            sign = -1
            index = 1
        }

        val current = StringBuilder()
        while (index < cleaned.length) {
            val ch = cleaned[index]
            when {
                ch in '0'..'9' || ch == '.' -> current.append(ch)
                ch == '+' || ch == '-' -> {
                    if (current.isEmpty()) return null
                    terms.add(sign to current.toString())
                    current.clear()
                    sign = if (ch == '+') 1 else -1
                }
                else -> return null
            }
            index++
        }

        if (current.isEmpty()) {
            // Trailing operator like "120+" — evaluate prefix if valid, else null
            return if (terms.isNotEmpty()) sumTerms(terms) else null
        }
        terms.add(sign to current.toString())
        return sumTerms(terms)
    }

    fun evaluatePositiveMinorOrZero(expression: String): Long =
        (evaluateToMinorOrNull(expression) ?: 0L).coerceAtLeast(0L)

    fun formatMinorAsInput(amountMinor: Long): String {
        val absMinor = kotlin.math.abs(amountMinor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        return if (cents == 0L) {
            whole.toString()
        } else {
            "$whole.${cents.toString().padStart(2, '0')}"
        }
    }

    private fun sumTerms(terms: List<Pair<Int, String>>): Long? {
        var totalMinor = 0L
        for ((sign, rawNumber) in terms) {
            if (rawNumber.count { it == '.' } > 1 || rawNumber == ".") return null
            val decimal = runCatching { BigDecimal(rawNumber) }.getOrNull() ?: return null
            val minor = decimal
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .toLong()
            totalMinor += sign * minor
        }
        return totalMinor.coerceIn(-MAX_MINOR_VALUE, MAX_MINOR_VALUE)
    }
}
