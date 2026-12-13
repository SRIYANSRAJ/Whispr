package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GroqApiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    fun isKeyLikelyValid(apiKey: String): Boolean =
        KEY_REGEX.matches(apiKey.trim())

    suspend fun transcribeAudio(
        apiKey: String,
        wavBytes: ByteArray,
        language: String,
        dictionaryTerms: List<String>,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(isKeyLikelyValid(cleanKey)) {
            "Add your Groq API key in Settings first."
        }

        val hint = dictionaryTerms
            .joinToString(", ")
            .replace(Regex("[^\\w ,.\\-]"), "")
            .take(400)

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", "whisper-large-v3-turbo")
            .addFormDataPart("response_format", "text")
            .addFormDataPart(
                "file",
                "whispr.wav",
                wavBytes.toRequestBody("audio/wav".toMediaType())
            )

        if (language != "auto" && language.isNotBlank()) {
            bodyBuilder.addFormDataPart("language", language)
        }
        if (hint.isNotEmpty()) {
            bodyBuilder.addFormDataPart("prompt", hint)
        }

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/audio/transcriptions")
            .header("Authorization", "Bearer $cleanKey")
            .post(bodyBuilder.build())
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful || rawBody.startsWith("{\"error\"")) {
                val msg = extractErrorMessage(rawBody) ?: "Groq transcription failed (${response.code})"
                throw IllegalStateException(msg)
            }
            rawBody
        }
    }

    suspend fun chatCompletion(
        apiKey: String,
        prompt: String,
        bigModel: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(isKeyLikelyValid(cleanKey)) {
            "Groq API key is missing or invalid."
        }
        val model = if (bigModel) "openai/gpt-oss-120b" else "openai/gpt-oss-20b"
        val json = JSONObject().apply {
            put("model", model)
            put("temperature", 0.2)
            put("reasoning_effort", "low")
            put("max_completion_tokens", 2000)
            put(
                "messages",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    }
                )
            )
        }

        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .post(json.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = extractErrorMessage(rawBody) ?: "Groq chat failed (${response.code})"
                throw IllegalStateException(msg)
            }
            val parsed = JSONObject(rawBody)
            val content = parsed.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
            if (content.isNullOrEmpty()) {
                val msg = extractErrorMessage(rawBody) ?: "Groq returned an empty response"
                throw IllegalStateException(msg)
            }
            content
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            rawBody.takeIf { it.isNotBlank() }?.take(200)
        }
    }

    companion object {
        private val KEY_REGEX = Regex("^[A-Za-z0-9_\\-]{20,}$")
    }
}
