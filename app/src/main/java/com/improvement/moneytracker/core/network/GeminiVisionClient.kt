package com.improvement.moneytracker.core.network

import android.util.Base64
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GeminiInlineData(
    @SerialName("mime_type") val mimeType: String,
    val data: String
)

@Serializable
private data class GeminiPart(
    val text: String? = null,
    @SerialName("inline_data") val inlineData: GeminiInlineData? = null
)

@Serializable
private data class GeminiContent(
    val role: String = "user",
    val parts: List<GeminiPart>
)

@Serializable
private data class GeminiGenerationConfig(
    val temperature: Double = 0.2,
    @SerialName("response_mime_type") val responseMimeType: String = "application/json",
    @SerialName("max_output_tokens") val maxOutputTokens: Int? = null
)

@Serializable
private data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    @SerialName("generation_config") val generationConfig: GeminiGenerationConfig
)

@Singleton
class GeminiVisionClient @Inject constructor(
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun analyzeReceiptImage(
        jpegBytes: ByteArray,
        prompt: String,
        apiKey: String,
        preferredModel: String = MoneySettingsDataStore.DEFAULT_GEMINI_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payloadJson = json.encodeToString(
            GeminiGenerateRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(
                            GeminiPart(text = prompt),
                            GeminiPart(
                                inlineData = GeminiInlineData(
                                    mimeType = "image/jpeg",
                                    data = base64Image
                                )
                            )
                        )
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    temperature = 0.2,
                    responseMimeType = "application/json",
                    maxOutputTokens = 1024
                )
            )
        )
        executeWithFallbackModels(cleanKey, preferredModel, payloadJson)
    }

    suspend fun generateTextJson(
        prompt: String,
        apiKey: String,
        preferredModel: String = MoneySettingsDataStore.DEFAULT_GEMINI_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
        }
        val payloadJson = json.encodeToString(
            GeminiGenerateRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
                generationConfig = GeminiGenerationConfig(
                    temperature = 0.3,
                    responseMimeType = "application/json",
                    maxOutputTokens = 700
                )
            )
        )
        executeWithFallbackModels(cleanKey, preferredModel, payloadJson)
    }

    suspend fun testApiKey(
        apiKey: String,
        preferredModel: String = MoneySettingsDataStore.DEFAULT_GEMINI_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a Gemini API key first."))
        }
        val model = preferredModel.trim().ifEmpty { MoneySettingsDataStore.DEFAULT_GEMINI_MODEL }
        val payloadJson = json.encodeToString(
            GeminiGenerateRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = "Reply with {\"ok\":true}")))),
                generationConfig = GeminiGenerationConfig(
                    temperature = 0.0,
                    responseMimeType = "application/json",
                    maxOutputTokens = 16
                )
            )
        )
        val response = executeGenerateContent(trimmedKey, model, payloadJson)
        when {
            response.isNetworkError -> Result.failure(
                IOException("Network error: ${response.networkMessage ?: "check internet"}")
            )
            response.code in 200..299 -> Result.success("Connected! Gemini $model is ready.")
            response.code == 401 || response.code == 403 -> Result.failure(
                IllegalStateException("Invalid or unauthorized Gemini API key (HTTP ${response.code}).")
            )
            response.code == 429 -> Result.failure(
                IllegalStateException("Gemini quota busy (HTTP 429). Key is valid.")
            )
            else -> Result.failure(
                IllegalStateException("Gemini returned HTTP ${response.code}.")
            )
        }
    }

    private fun executeWithFallbackModels(
        apiKey: String,
        preferredModel: String,
        payloadJson: String
    ): Result<String> {
        val cleanModel = preferredModel.trim().ifEmpty { MoneySettingsDataStore.DEFAULT_GEMINI_MODEL }
        val modelsToTry = (listOf(cleanModel) + FALLBACK_MODELS).distinct()

        var lastHttpCode = 0
        for (model in modelsToTry) {
            val response = executeGenerateContent(apiKey, model, payloadJson)
            when {
                response.isNetworkError -> return Result.failure(
                    IOException(response.networkMessage ?: "No internet connection or request timed out.")
                )
                response.code in 200..299 -> {
                    val candidateText = extractFirstCandidateText(response.body)
                    return if (!candidateText.isNullOrBlank()) {
                        Result.success(candidateText)
                    } else {
                        Result.failure(IllegalStateException("Gemini returned an empty response."))
                    }
                }
                response.code == 404 -> {
                    lastHttpCode = 404
                    continue
                }
                response.code == 401 || response.code == 403 -> return Result.failure(
                    IllegalStateException("Gemini API key was rejected (HTTP ${response.code}).")
                )
                response.code == 429 -> return Result.failure(
                    IllegalStateException("Gemini rate limit reached (HTTP 429).")
                )
                else -> return Result.failure(
                    IllegalStateException("Gemini returned HTTP ${response.code}.")
                )
            }
        }
        return Result.failure(IllegalStateException("Gemini model unavailable (HTTP $lastHttpCode)."))
    }

    private fun executeGenerateContent(
        apiKey: String,
        model: String,
        payloadJson: String
    ): HttpResponseResult {
        val safeModel = model.replace(Regex("[^a-zA-Z0-9._-]"), "")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return try {
            httpClient.newCall(request).execute().use { res ->
                HttpResponseResult(
                    code = res.code,
                    body = res.body?.string().orEmpty()
                )
            }
        } catch (e: IOException) {
            HttpResponseResult(code = 0, body = "", isNetworkError = true, networkMessage = e.message)
        }
    }

    internal fun extractFirstCandidateText(responseBody: String): String? {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull()
            ?: return null
        val candidates = root["candidates"] as? JsonArray ?: return null
        val first = candidates.firstOrNull() as? JsonObject ?: return null
        val content = first["content"] as? JsonObject ?: return null
        val parts = content["parts"] as? JsonArray ?: return null
        for (part in parts) {
            val map = part as? JsonObject ?: continue
            val text = map["text"]?.jsonPrimitive?.contentOrNull
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    internal data class HttpResponseResult(
        val code: Int,
        val body: String,
        val isNetworkError: Boolean = false,
        val networkMessage: String? = null
    )

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val SUPPORTED_MODELS = listOf("gemini-2.5-flash", "gemini-2.0-flash")
        private val FALLBACK_MODELS = listOf("gemini-2.5-flash", "gemini-2.0-flash")
    }
}
