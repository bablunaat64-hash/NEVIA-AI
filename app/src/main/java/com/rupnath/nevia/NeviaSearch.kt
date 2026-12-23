package com.rupnath.nevia

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

// Internet search। Background thread से ही बुलाएँ।
// User की अपनी key हो तो सीधे Tavily, वरना NEVIA server।
object NeviaSearch {
    private const val SERVER = "https://nevia-server.kkrr04681.workers.dev"

    class Result(val notes: String, val links: List<String>)

    // link दिया हो तो वही page पढ़ते हैं, वरना search करते हैं
    fun find(apiKey: String?, query: String): Result {
        val link = Regex("https?://\\S+").find(query)?.value
        return if (link != null) read(apiKey, link) else search(apiKey, query)
    }

    private fun search(apiKey: String?, query: String): Result {
        val body = JSONObject()
            .put("query", query)
            .put("max_results", 5)
            .put("search_depth", "basic")
        val results = post(apiKey, "search", body).getJSONArray("results")

        val notes = StringBuilder()
        val links = mutableListOf<String>()
        for (i in 0 until results.length()) {
            val item = results.getJSONObject(i)
            val url = item.getString("url")
            links.add(url)
            notes.append(item.optString("title")).append('\n')
                .append(url).append('\n')
                .append(item.optString("content").take(1500)).append("\n\n")
        }
        return Result(notes.toString(), links)
    }

    private fun read(apiKey: String?, link: String): Result {
        val body = JSONObject().put("urls", JSONArray().put(link))
        val results = post(apiKey, "extract", body).getJSONArray("results")
        if (results.length() == 0) throw IllegalStateException("यह website पढ़ी नहीं गई")
        val page = results.getJSONObject(0).optString("raw_content").take(8000)
        return Result(page, listOf(link))
    }

    private fun post(apiKey: String?, path: String, body: JSONObject): JSONObject {
        val base = if (apiKey != null) "https://api.tavily.com" else SERVER
        val connection = URL("$base/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            if (apiKey != null) {
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IllegalStateException(problem(code, detail.orEmpty(), apiKey != null))
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text)
        } catch (e: java.net.UnknownHostException) {
            throw IOException(e)
        } finally {
            connection.disconnect()
        }
    }

    private fun problem(code: Int, detail: String, ownKey: Boolean): String {
        // हमारे server की रोज़ की सीमा वाला संदेश
        if (!ownKey && code == 429) {
            val message = try {
                JSONObject(detail).getJSONObject("error").getString("message")
            } catch (e: JSONException) {
                ""
            }
            if (message.startsWith("PerDay: ")) return message.removePrefix("PerDay: ")
        }
        return when (code) {
            401, 403 -> "Search key गलत है"
            429, 432, 433 -> "इस महीने की free search सीमा पूरी हो गई"
            else -> "Search नहीं हो पाया ($code)"
        }
    }
}
