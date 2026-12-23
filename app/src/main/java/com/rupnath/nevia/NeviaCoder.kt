package com.rupnath.nevia

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

// Create section का दिमाग। Project की files यहाँ याद रहती हैं।
object NeviaCoder {
    private const val BASE =
        "https://generativelanguage.googleapis.com/v1beta/models/"

    private const val RULES =
        "You are NEVIA's coding assistant. Build or fix websites and Android apps " +
            "as the user asks. Return only the files you create or change, each with its " +
            "complete content. Never shorten code with placeholders. Do not touch " +
            "unrelated code. For websites use flat file names such as index.html, " +
            "style.css and script.js. Never put API keys or passwords in code. " +
            "In note, explain briefly in simple Hindi what you did and anything unfinished."

    private val main = Handler(Looper.getMainLooper())
    private val project = linkedMapOf<String, String>()
    private val requests = mutableListOf<String>()
    private var store: SharedPreferences? = null
    private var generation = 0

    fun files(): Map<String, String> = LinkedHashMap(project)

    fun history(): List<String> = requests.toList()

    // app खुलने पर पिछला project वापस लाता है
    fun load(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext
            .getSharedPreferences("nevia_create", Context.MODE_PRIVATE)
        store = prefs
        try {
            val saved = JSONObject(prefs.getString("project", null) ?: return)
            val files = saved.getJSONArray("files")
            for (i in 0 until files.length()) {
                val file = files.getJSONObject(i)
                project[file.getString("name")] = file.getString("content")
            }
            val asked = saved.getJSONArray("requests")
            for (i in 0 until asked.length()) requests.add(asked.getString(i))
        } catch (e: JSONException) {
            project.clear()
            requests.clear()
        }
    }

    private fun keep() {
        val files = JSONArray()
        project.forEach { (name, code) ->
            files.put(JSONObject().put("name", name).put("content", code))
        }
        val asked = JSONArray()
        requests.takeLast(10).forEach { asked.put(it) }
        val saved = JSONObject().put("files", files).put("requests", asked)
        store?.edit()?.putString("project", saved.toString())?.apply()
    }

    fun reset() {
        generation++
        project.clear()
        requests.clear()
        store?.edit()?.remove("project")?.apply()
    }

    fun ask(
        apiKey: String,
        instruction: String,
        image: ByteArray?,
        imageType: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val body = body(instruction, image, imageType)
        val started = generation

        Thread {
            try {
                val result = askWithFallback(apiKey, body)
                val changed = result.getJSONArray("files")
                val updates = linkedMapOf<String, String>()
                for (i in 0 until changed.length()) {
                    val file = changed.getJSONObject(i)
                    updates[file.getString("name")] = file.getString("content")
                }
                val note = result.optString("note")
                main.post {
                    if (started == generation) {
                        project.putAll(updates)
                        requests.add(instruction)
                        keep()
                    }
                    onDone(note)
                }
            } catch (e: IOException) {
                main.post { onError("Internet check कीजिए") }
            } catch (e: Exception) {
                main.post { onError(e.message ?: "Code नहीं बन पाया") }
            }
        }.start()
    }

    private fun text(value: String) = JSONObject().put("text", value)

    // हर बार पूरा project भेजते हैं, ताकि model बदलने पर भी संदर्भ रहे
    private fun body(instruction: String, image: ByteArray?, imageType: String): String {
        val prompt = StringBuilder()
        if (requests.isNotEmpty()) {
            prompt.append("Earlier requests:\n")
            requests.takeLast(10).forEach { prompt.append("- ").append(it).append('\n') }
        }
        project.forEach { (name, code) ->
            prompt.append("\n=== FILE: ").append(name).append(" ===\n").append(code).append('\n')
        }
        prompt.append("\nNew request: ").append(instruction)

        val parts = JSONArray().put(text(prompt.toString()))
        if (image != null) {
            val data = JSONObject()
                .put("mimeType", imageType)
                .put("data", Base64.encodeToString(image, Base64.NO_WRAP))
            parts.put(JSONObject().put("inlineData", data))
        }

        val string = JSONObject().put("type", "STRING")
        val file = JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject().put("name", string).put("content", string))
            .put("required", JSONArray().put("name").put("content"))
        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("note", string)
                    .put("files", JSONObject().put("type", "ARRAY").put("items", file))
            )
            .put("required", JSONArray().put("note").put("files"))

        return JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(text(RULES))))
            .put(
                "contents",
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", schema)
            )
            .toString()
    }

    private class ApiError(val code: Int, val detail: String) : Exception()

    private fun askWithFallback(apiKey: String, body: String): JSONObject {
        var problem = "Free limit पूरी हो गई, थोड़ी देर बाद कोशिश करें"
        var networkFailures = 0

        for (model in NeviaModels.ready(NeviaModels.SMART)) {
            try {
                return request(model, apiKey, body)
            } catch (e: ApiError) {
                if (e.code == 401 || e.code == 403 || e.detail.contains("API_KEY_INVALID")) {
                    throw IllegalStateException("Key में दिक्कत है (${e.code})")
                }
                when (e.code) {
                    429 -> NeviaModels.rest(model, if (e.detail.contains("PerDay")) 3600 else 60)
                    404 -> NeviaModels.rest(model, 21600)
                    in 500..599 -> NeviaModels.rest(model, 30)
                }
                if (e.code != 429) problem = "Gemini से जवाब नहीं आया (${e.code})"
            } catch (e: IOException) {
                if (++networkFailures >= 2) throw e
                problem = "Internet check कीजिए"
            } catch (e: JSONException) {
                problem = "Gemini का जवाब समझ नहीं आया"
            }
        }
        throw IllegalStateException(problem)
    }

    private fun request(model: String, apiKey: String, body: String): JSONObject {
        val connection = URL("$BASE$model:generateContent").openConnection() as HttpURLConnection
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

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val candidate = JSONObject(response).getJSONArray("candidates").getJSONObject(0)
            if (candidate.optString("finishReason") == "MAX_TOKENS") {
                throw IllegalStateException("काम बहुत बड़ा है, छोटे हिस्से में बताइए")
            }
            val parts = candidate.getJSONObject("content").getJSONArray("parts")
            val answer = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                if (!part.optBoolean("thought")) answer.append(part.optString("text"))
            }
            return JSONObject(answer.toString())
        } finally {
            connection.disconnect()
        }
    }
}
