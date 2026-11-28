package com.aether.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Optional OpenAI-compatible HTTPS chat. No provider is preconfigured. */
object IntelligenceClient {
    fun chat(endpoint: String, model: String, apiKey: String, message: String): String {
        require(endpoint.startsWith("https://")) { "Use a secure HTTPS endpoint." }
        val url = endpoint.trimEnd('/') + "/chat/completions"
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 45000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        if (apiKey.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer $apiKey")
        try {
            val payload = JSONObject().put("model", model).put("messages",
                org.json.JSONArray().put(JSONObject().put("role", "user").put("content", message)))
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("Provider returned HTTP $code: " + body.take(350))
            return JSONObject(body).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } finally { connection.disconnect() }
    }
}
