package dev.rpkeyboard

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/** Вызовы ИИ через HttpURLConnection, без OkHttp/Retrofit. Работает в фоновом потоке — вызывающий код сам запускает поток. */
object AiClient {

    sealed class Result {
        data class Ok(val text: String) : Result()
        data class Error(val message: String) : Result()
    }

    fun generate(settings: Settings, seed: String): Result {
        return when (settings.provider) {
            Settings.Provider.GEMINI -> generateGemini(settings, seed)
            Settings.Provider.CLAUDE -> generateClaude(settings, seed)
        }
    }

    private fun generateGemini(settings: Settings, seed: String): Result {
        val key = settings.geminiKey
        if (key.isBlank()) return Result.Error("Вставь ключ Gemini в настройках RP Keyboard (Google AI Studio, бесплатно).")
        val body = JSONObject().apply {
            put("model", settings.geminiModel)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", PromptBuilder.systemPrompt(settings)))
                put(JSONObject().put("role", "user").put("content", PromptBuilder.userPrompt(seed)))
            })
            put("temperature", 0.9)
            put("max_tokens", 400)
        }
        return try {
            val json = postJson(Settings.GEMINI_URL, body.toString(), mapOf("Authorization" to "Bearer $key"))
            val text = json.optJSONArray("choices")
                ?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
            if (text.isBlank()) Result.Error("Gemini вернул пустой ответ. Попробуй ещё раз.")
            else Result.Ok(TextPostProcessor.process(text))
        } catch (e: Exception) {
            Result.Error("Ошибка Gemini: ${e.message}")
        }
    }

    private fun generateClaude(settings: Settings, seed: String): Result {
        val key = settings.claudeKey
        if (key.isBlank()) return Result.Error("Вставь ключ Claude в настройках (или переключи провайдера на Gemini).")
        val body = JSONObject().apply {
            put("model", Settings.MODEL_CLAUDE_HAIKU)
            put("max_tokens", 400)
            put("system", PromptBuilder.systemPrompt(settings))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "user").put("content", PromptBuilder.userPrompt(seed)))
            })
        }
        return try {
            val json = postJson(
                Settings.CLAUDE_URL, body.toString(),
                mapOf(
                    "x-api-key" to key,
                    "anthropic-version" to "2023-06-01",
                    "anthropic-dangerous-direct-browser-access" to "true"
                )
            )
            val text = json.optJSONArray("content")
                ?.optJSONObject(0)?.optString("text").orEmpty()
            if (text.isBlank()) Result.Error("Claude вернул пустой ответ. Попробуй ещё раз.")
            else Result.Ok(TextPostProcessor.process(text))
        } catch (e: Exception) {
            Result.Error("Ошибка Claude: ${e.message}")
        }
    }

    private fun postJson(urlStr: String, body: String, headers: Map<String, String>): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 60_000
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("HTTP $code: ${text.take(300)}")
        return JSONObject(text)
    }
}
