package com.improvement.moneytracker.core.network

import android.util.Base64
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
private data class DeepSeekMessage(
    val role: String,
    val content: String
)

@Serializable
private data class DeepSeekResponseFormat(
    val type: String = "json_object"
)

@Serializable
private data class DeepSeekChatRequest(
    val model: String,
    val messages: List<DeepSeekMessage>,
    @SerialName("response_format") val responseFormat: DeepSeekResponseFormat? = null,
    val temperature: Double = 0.3,
    @SerialName("max_tokens") val maxTokens: Int = 550
)

@Serializable
private data class DeepSeekVisionImageUrl(
    val url: String
)

@Serializable
private data class DeepSeekVisionPart(
    val type: String,
    val text: String? = null,
    @SerialName("image_url") val imageUrl: DeepSeekVisionImageUrl? = null
)

@Serializable
private data class DeepSeekVisionMessage(
    val role: String,
    val content: List<DeepSeekVisionPart>
)

@Serializable
private data class DeepSeekVisionRequest(
    val model: String,
    val messages: List<DeepSeekVisionMessage>,
    @SerialName("response_format") val responseFormat: DeepSeekResponseFormat = DeepSeekResponseFormat(),
    val temperature: Double = 0.2
)

@Singleton
class DeepSeekCoachClient @Inject constructor(
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun generateChatJson(
        prompt: String,
        apiKey: String,
        preferredModel: String = DEFAULT_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("DeepSeek API key is not configured."))
        }
        val modelsToTry = listOf(sanitizeModel(preferredModel), DEFAULT_MODEL).distinct()
        var lastHttpCode = 0
        for (model in modelsToTry) {
            val payloadJson = json.encodeToString(
                DeepSeekChatRequest(
                    model = model,
                    messages = listOf(DeepSeekMessage(role = "user", content = prompt)),
                    responseFormat = DeepSeekResponseFormat("json_object"),
                    temperature = 0.3,
                    maxTokens = 550
                )
            )
            val response = executePost(cleanKey, payloadJson)
            when {
                response.isNetworkError -> return@withContext Result.failure(
                    IOException(response.networkMessage ?: "Offline mode — network error")
                )
                response.code in 200..299 -> {
                    val content = extractOpenAiChoiceContent(response.body)
                    return@withContext if (!content.isNullOrBlank()) {
                        Result.success(content)
                    } else {
                        Result.failure(IllegalStateException("DeepSeek returned an empty response."))
                    }
                }
                response.code == 404 -> {
                    lastHttpCode = 404
                    continue
                }
                response.code == 401 || response.code == 403 -> return@withContext Result.failure(
                    IllegalStateException("Invalid DeepSeek API key (HTTP ${response.code}).")
                )
                response.code == 402 -> return@withContext Result.failure(
                    IllegalStateException("Insufficient DeepSeek balance (HTTP 402).")
                )
                response.code == 429 -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek rate limit reached (HTTP 429).")
                )
                else -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek returned HTTP ${response.code}.")
                )
            }
        }
        Result.failure(IllegalStateException("DeepSeek model unavailable (HTTP $lastHttpCode)."))
    }

    suspend fun analyzeVisionImage(
        jpegBytes: ByteArray,
        prompt: String,
        apiKey: String,
        preferredModel: String = VISION_DEFAULT_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("DeepSeek API key is not configured."))
        }
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val trimmed = preferredModel.trim()
        val firstVisionModel = if (trimmed.contains("flash", ignoreCase = true) || trimmed.contains("vision", ignoreCase = true)) {
            trimmed
        } else {
            VISION_DEFAULT_MODEL
        }
        val modelsToTry = (listOf(firstVisionModel) + VISION_FALLBACK_MODELS).distinct()

        var lastHttpCode = 0
        for (model in modelsToTry) {
            val payloadJson = json.encodeToString(
                DeepSeekVisionRequest(
                    model = model,
                    messages = listOf(
                        DeepSeekVisionMessage(
                            role = "user",
                            content = listOf(
                                DeepSeekVisionPart(type = "text", text = prompt),
                                DeepSeekVisionPart(
                                    type = "image_url",
                                    imageUrl = DeepSeekVisionImageUrl(
                                        url = "data:image/jpeg;base64,$base64Image"
                                    )
                                )
                            )
                        )
                    ),
                    temperature = 0.2
                )
            )
            val response = executePost(cleanKey, payloadJson)
            when {
                response.isNetworkError -> return@withContext Result.failure(
                    IOException(response.networkMessage ?: "Network error")
                )
                response.code in 200..299 -> {
                    val content = extractOpenAiChoiceContent(response.body)
                    return@withContext if (!content.isNullOrBlank()) {
                        Result.success(content)
                    } else {
                        Result.failure(IllegalStateException("DeepSeek returned an empty response."))
                    }
                }
                response.code == 404 -> {
                    lastHttpCode = 404
                    continue
                }
                response.code == 401 || response.code == 403 -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek API key was rejected (HTTP ${response.code}).")
                )
                response.code == 402 -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek account has insufficient balance (HTTP 402).")
                )
                response.code == 429 -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek rate limit reached (HTTP 429).")
                )
                else -> return@withContext Result.failure(
                    IllegalStateException("DeepSeek returned HTTP ${response.code}.")
                )
            }
        }
        Result.failure(IllegalStateException("DeepSeek vision unavailable (HTTP $lastHttpCode)."))
    }

    suspend fun testApiKey(
        apiKey: String,
        preferredModel: String = DEFAULT_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a DeepSeek API key first."))
        }
        val model = sanitizeModel(preferredModel)
        val payloadJson = json.encodeToString(
            DeepSeekChatRequest(
                model = model,
                messages = listOf(DeepSeekMessage(role = "user", content = "Reply with OK")),
                responseFormat = null,
                temperature = 0.0,
                maxTokens = 8
            )
        )
        val response = executePost(trimmedKey, payloadJson)
        when {
            response.isNetworkError -> Result.failure(
                IOException("Network error: ${response.networkMessage ?: "check internet"}")
            )
            response.code in 200..299 -> Result.success("Connected! DeepSeek $model is ready.")
            response.code == 401 || response.code == 403 -> Result.failure(
                IllegalStateException("Invalid or unauthorized DeepSeek API key (HTTP ${response.code}).")
            )
            response.code == 402 -> Result.failure(
                IllegalStateException("Insufficient DeepSeek balance (HTTP 402). Top up at platform.deepseek.com.")
            )
            response.code == 429 -> Result.failure(
                IllegalStateException("Rate limit reached (HTTP 429). Key is valid but quota is busy.")
            )
            else -> Result.failure(IllegalStateException("DeepSeek returned HTTP ${response.code}."))
        }
    }

    private fun executePost(apiKey: String, payloadJson: String): GeminiVisionClient.HttpResponseResult {
        val request = Request.Builder()
            .url(DEEPSEEK_ENDPOINT)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return try {
            httpClient.newCall(request).execute().use { res ->
                GeminiVisionClient.HttpResponseResult(
                    code = res.code,
                    body = res.body?.string().orEmpty()
                )
            }
        } catch (e: IOException) {
            GeminiVisionClient.HttpResponseResult(
                code = 0,
                body = "",
                isNetworkError = true,
                networkMessage = e.message
            )
        }
    }

    internal fun extractOpenAiChoiceContent(responseBody: String): String? {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull()
            ?: return null
        val choices = root["choices"] as? JsonArray ?: return null
        val first = choices.firstOrNull() as? JsonObject ?: return null
        val message = first["message"] as? JsonObject ?: return null
        return when (val content = message["content"]) {
            is kotlinx.serialization.json.JsonPrimitive -> content.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonArray -> content.mapNotNull { part ->
                (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            }.joinToString("\n").takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private fun sanitizeModel(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) DEFAULT_MODEL else trimmed
    }

    companion object {
        private const val DEEPSEEK_ENDPOINT = "https://api.deepseek.com/chat/completions"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val DEFAULT_MODEL = "deepseek-chat"
        private const val VISION_DEFAULT_MODEL = "deepseek-flash"
        private val VISION_FALLBACK_MODELS = listOf("deepseek-flash", "deepseek-v4-flash-vision-exp")
        val SUPPORTED_MODELS = listOf("deepseek-chat", "deepseek-flash", "deepseek-reasoner")
    }
}
