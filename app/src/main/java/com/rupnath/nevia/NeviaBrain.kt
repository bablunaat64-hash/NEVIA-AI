package com.rupnath.nevia

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object NeviaBrain {
    private const val URL_CHAT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"

    private const val PERSONALITY =
        "You are NEVIA, a friendly, warm, slightly playful female AI assistant on an Android phone. " +
            "Call the user Boss. Reply in the user's language: Hindi, English or Hinglish. " +
            "Keep replies short, usually 1 to 3 sentences, plain text without markdown or emoji. " +
            "You are an AI, never claim to be human. If you do not know something, say so. " +
            "You cannot control the phone yet, so never claim you performed an action."

    private val main = Handler(Looper.getMainLooper())
    private val history = mutableListOf<Pair<String, String>>()

    fun ask(
        apiKey: String,
        question: String,
        onReply: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val past = history.takeLast(10)

        Thread {
            try {
                val reply = request(apiKey, past, question)
                main.post {
                    history.add("user" to question)
                    history.add("model" to reply)
                    onReply(reply)
                }
            } catch (e: IOException) {
                main.post { onError("Internet check कीजिए") }
            } catch (e: Exception) {
                main.post { onError(e.message ?: "जवाब नहीं आया") }
            }
        }.start()
    }

    private fun message(role: String, text: String) = JSONObject()
        .put("role", role)
        .put("parts", JSONArray().put(JSONObject().put("text", text)))

    private fun request(
        apiKey: String,
        past: List<Pair<String, String>>,
        question: String
    ): String {
        val contents = JSONArray()
        past.forEach { contents.put(message(it.first, it.second)) }
        contents.put(message("user", question))

        val body = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", PERSONALITY)))
            )
            .put("contents", contents)

        val connection = URL(URL_CHAT).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = connection.responseCode
            if (code != 200) {
                throw IllegalStateException(
                    when (code) {
                        400, 401, 403 -> "Key या request में दिक्कत है ($code)"
                        429 -> "Free limit पूरी हो गई, थोड़ी देर बाद पूछिए"
                        else -> "Gemini से जवाब नहीं आया ($code)"
                    }
                )
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val parts = JSONObject(response)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")

            val answer = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                if (!part.optBoolean("thought")) answer.append(part.optString("text"))
            }
            return answer.toString().trim().ifEmpty { "इसका जवाब मैं नहीं दे पाई, Boss।" }
        } finally {
            connection.disconnect()
        }
    }
}
