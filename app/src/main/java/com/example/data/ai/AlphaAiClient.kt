package com.example.data.ai

import android.util.Base64
import com.example.data.preferences.AiProvider
import com.example.data.preferences.AlphaSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class AlphaAiClient {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateResponse(
        settings: AlphaSettings,
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String,
        screenCaptureJpeg: ByteArray? = null
    ): Result<AlphaParsedResponse> = withContext(Dispatchers.IO) {
        if (!settings.isApiConfigured) {
            return@withContext Result.failure(
                IllegalStateException("AI API anahtarı henüz ayarlanmadı. Lütfen Ayarlar'dan API anahtarınızı girin.")
            )
        }

        return@withContext try {
            val rawText = when (settings.provider) {
                AiProvider.GEMINI -> callGemini(
                    settings = settings,
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    imageBytes = screenCaptureJpeg
                )
                AiProvider.OPENAI,
                AiProvider.GROQ,
                AiProvider.OPENROUTER,
                AiProvider.CUSTOM -> callOpenAiCompatible(
                    settings = settings,
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    imageBytes = screenCaptureJpeg
                )
            }
            Result.success(AlphaResponseParser.parse(rawText))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(settings: AlphaSettings): Result<String> {
        return generateResponse(
            settings = settings,
            systemPrompt = "Yanıtını JSON olarak ver: {\"reply\": \"Bağlantı başarılı!\", \"action\": \"NONE\", \"params\": {}}",
            history = emptyList(),
            userMessage = "Merhaba Alpha, test bağlantısı.",
            screenCaptureJpeg = null
        ).map { it.reply }
    }

    private fun callGemini(
        settings: AlphaSettings,
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String,
        imageBytes: ByteArray?
    ): String {
        val model = settings.effectiveModel.removePrefix("models/")
        val url = "${settings.effectiveBaseUrl}/models/$model:generateContent?key=${settings.apiKey.trim()}"

        val contents = JSONArray()
        for (turn in history.takeLast(10)) {
            contents.put(
                JSONObject().apply {
                    put("role", if (turn.isUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                }
            )
        }

        val currentParts = JSONArray()
        currentParts.put(JSONObject().put("text", userMessage))
        if (imageBytes != null && imageBytes.isNotEmpty()) {
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            currentParts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", b64)
                    }
                )
            )
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", currentParts)
            }
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.5)
                    put("maxOutputTokens", 1024)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(extractApiError(response.code, bodyString))
            }
            val json = JSONObject(bodyString)
            val candidates = json.optJSONArray("candidates")
            val first = candidates?.optJSONObject(0)
            val content = first?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                        append(partText)
                    }
                }
            }
            if (text.isBlank()) {
                throw IOException("Gemini API boş yanıt döndürdü.")
            }
            return text
        }
    }

    private fun callOpenAiCompatible(
        settings: AlphaSettings,
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String,
        imageBytes: ByteArray?
    ): String {
        val baseUrl = settings.effectiveBaseUrl.trimEnd('/')
        val url = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

        val messages = JSONArray()
        messages.put(
            JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
        )
        for (turn in history.takeLast(10)) {
            messages.put(
                JSONObject().apply {
                    put("role", if (turn.isUser) "user" else "assistant")
                    put("content", turn.text)
                }
            )
        }

        // Groq Llama text models reject array-based image_url unless multimodal; only attach image array if imageBytes provided
        if (imageBytes != null && imageBytes.isNotEmpty() && settings.provider != AiProvider.GROQ) {
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val userContent = JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "text")
                    put("text", userMessage)
                })
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                })
            }
            messages.put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", userContent)
                }
            )
        } else {
            messages.put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", settings.effectiveModel)
            put("messages", messages)
            put("temperature", 0.5)
            put("max_tokens", 1024)
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${settings.apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (settings.provider == AiProvider.OPENROUTER) {
            requestBuilder.addHeader("X-Title", "Alpha AI Assistant")
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(extractApiError(response.code, bodyString))
            }
            val json = JSONObject(bodyString)
            val choices = json.optJSONArray("choices")
            val message = choices?.optJSONObject(0)?.optJSONObject("message")
            val content = message?.optString("content", "").orEmpty()
            if (content.isBlank()) {
                throw IOException("AI API boş yanıt döndürdü.")
            }
            return content
        }
    }

    private fun extractApiError(code: Int, body: String): String {
        val parsedMsg = try {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        return when (code) {
            400 -> "Geçersiz API isteği (400): ${parsedMsg ?: "Model adını veya isteği kontrol edin."}"
            401, 403 -> "API anahtarı geçersiz veya yetkisiz ($code): ${parsedMsg ?: "Anahtarınızı kontrol edin."}"
            404 -> "Model veya uç nokta bulunamadı (404): ${parsedMsg ?: "Model adını kontrol edin."}"
            429 -> "API kullanım limiti aşıldı (429): ${parsedMsg ?: "Lütfen biraz bekleyin."}"
            else -> "API hatası ($code): ${parsedMsg ?: body.take(160)}"
        }
    }
}
