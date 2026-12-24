package com.rupnath.nevia

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

// Create के लिए Gemini का जवाब टुकड़ों में पढ़ता है
object NeviaStream {
    private const val BASE =
        "https://generativelanguage.googleapis.com/v1beta/models/"

    // partial: रुकने से पहले जितना जवाब आ चुका था
    class Failure(message: String, val partial: String = "") : Exception(message)

    private class ApiError(val code: Int, val detail: String) : Exception()

    // इसे background thread पर ही बुलाएँ
    fun run(
        apiKey: String,
        body: String,
        cancelled: () -> Boolean,
        onText: (String) -> Unit
    ): String {
        var problem = "Free limit पूरी हो गई, थोड़ी देर बाद कोशिश करें"
        var networkFailures = 0

        for (model in NeviaModels.ready(NeviaModels.SMART)) {
            if (cancelled()) throw Failure("रोक दिया गया")
            val answer = StringBuilder()
            try {
                read(model, apiKey, body, answer, cancelled, onText)
                return answer.toString()
            } catch (e: ApiError) {
                if (e.code == 401 || e.code == 403 || e.detail.contains("API_KEY_INVALID")) {
                    throw Failure("Key में दिक्कत है (${e.code})")
                }
                when (e.code) {
                    429 -> NeviaModels.rest(model, if (e.detail.contains("PerDay")) 3600 else 60)
                    404 -> NeviaModels.rest(model, 21600)
                    in 500..599 -> NeviaModels.rest(model, 30)
                }
                if (e.code != 429) problem = "Gemini से जवाब नहीं आया (${e.code})"
                // आधा जवाब दिख चुका हो तो दूसरा model शुरू नहीं करते
                if (answer.isNotEmpty()) throw Failure(problem, answer.toString())
            } catch (e: IOException) {
                problem = "Internet check कीजिए"
                if (answer.isNotEmpty()) {
                    throw Failure("Internet टूट गया, जवाब अधूरा है", answer.toString())
                }
                if (++networkFailures >= 2) throw Failure(problem)
            } catch (e: JSONException) {
                problem = "Gemini का जवाब समझ नहीं आया"
                if (answer.isNotEmpty()) throw Failure(problem, answer.toString())
            }
        }
        throw Failure(problem)
    }

    private fun read(
        model: String,
        apiKey: String,
        body: String,
        answer: StringBuilder,
        cancelled: () -> Boolean,
        onText: (String) -> Unit
    ) {
        val url = URL("$BASE$model:streamGenerateContent?alt=sse")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 180000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toByteArray()) }

            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw ApiError(code, detail.orEmpty())
            }

            var finish = ""
            connection.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (cancelled()) throw Failure("रोक दिया गया", answer.toString())
                    if (!line.startsWith("data:")) continue
                    val data = JSONObject(line.removePrefix("data:").trim())

                    data.optJSONObject("error")?.let {
                        throw ApiError(it.optInt("code"), it.toString())
                    }
                    if (data.optJSONObject("promptFeedback")?.has("blockReason") == true) {
                        throw Failure("Gemini ने इस request को रोक दिया")
                    }

                    val candidate =
                        data.optJSONArray("candidates")?.optJSONObject(0) ?: continue
                    val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
                    var added = false
                    for (i in 0 until (parts?.length() ?: 0)) {
                        val part = parts!!.getJSONObject(i)
                        val text = part.optString("text")
                        if (!part.optBoolean("thought") && text.isNotEmpty()) {
                            answer.append(text)
                            added = true
                        }
                    }
                    if (added) onText(answer.toString())
                    finish = candidate.optString("finishReason", finish)
                }
            }

            when (finish) {
                "STOP" -> if (answer.isEmpty()) throw JSONException("empty")
                "" -> throw IOException("stream रुक गई")
                "MAX_TOKENS" ->
                    throw Failure("काम बहुत बड़ा है, छोटे हिस्से में बताइए", answer.toString())
                else -> throw Failure("Gemini ने जवाब बीच में रोक दिया", answer.toString())
            }
        } finally {
            connection.disconnect()
        }
    }
}
