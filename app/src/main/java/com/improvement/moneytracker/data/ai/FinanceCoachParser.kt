package com.improvement.moneytracker.data.ai

import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.domain.FinanceCoachInsight
import com.improvement.moneytracker.domain.FinanceSuggestionItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object FinanceCoachParser {

    private val parserJson = Json { ignoreUnknownKeys = true }

    fun parse(
        rawContent: String,
        source: AnalysisSource = AnalysisSource.DEEPSEEK
    ): FinanceCoachInsight? {
        val jsonSlice = extractJsonObject(rawContent) ?: return null
        val root = runCatching { parserJson.parseToJsonElement(jsonSlice) as? JsonObject }.getOrNull()
            ?: return null

        val headline = root.stringValue("headline")?.trim().orEmpty()
        val summary = root.stringValue("summary")?.trim().orEmpty()
        if (headline.isEmpty() && summary.isEmpty()) return null

        val highlights = (root["highlights"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()

        val suggestions = (root["suggestions"] as? JsonArray)
            ?.mapNotNull { entry ->
                val obj = entry as? JsonObject ?: return@mapNotNull null
                val title = obj.stringValue("title")?.trim().orEmpty()
                val badge = obj.stringValue("action_badge", "actionBadge")?.trim().orEmpty()
                val detail = obj.stringValue("detail")?.trim().orEmpty()
                if (title.isNotEmpty() && detail.isNotEmpty()) {
                    FinanceSuggestionItem(
                        title = title,
                        actionBadge = badge.ifEmpty { "Tip" },
                        detail = detail
                    )
                } else {
                    null
                }
            }
            .orEmpty()

        return FinanceCoachInsight(
            headline = headline.ifEmpty { "Spending & Budget Coach" },
            summary = summary.ifEmpty { "Keep daily spending inside your safe-to-spend allowance." },
            highlights = highlights.take(4),
            suggestions = suggestions.take(4),
            source = source
        )
    }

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

    private fun JsonObject.stringValue(vararg keys: String): String? {
        for (key in keys) {
            val el = this[key] as? JsonPrimitive ?: continue
            if (el.isString) return el.contentOrNull
        }
        return null
    }
}
