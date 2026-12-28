package com.rupnath.nevia

import android.content.Context
import android.text.TextUtils
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Tasks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Blogger: पुरानी posts, नया draft, और "हाँ" के बाद publish
// run() और confirm() को background thread से ही बुलाना है
object NeviaBlogger {
    private const val API = "https://www.googleapis.com/blogger/v3"

    // (blog id, post id) जो "हाँ" का इंतज़ार कर रहा है
    private var pending: Pair<String, String>? = null

    val waiting: Boolean get() = pending != null

    fun cancel() {
        pending = null
    }

    // cmd: recent | draft <शीर्षक> | <लिखाई> | publish <postId>
    fun run(context: Context, cmd: String): String {
        pending = null
        if (!NeviaGoogle.connected(context, NeviaService.BLOGGER)) {
            return "Blogger जुड़ा नहीं है। Connected screen में Connect दबाइए"
        }
        return withToken(context) { token ->
            val blogs = JSONObject(send("$API/users/self/blogs", token, null))
                .optJSONArray("items")
            if (blogs == null || blogs.length() == 0) {
                "इस account में कोई blog नहीं है। पहले blogger.com पर blog बनाइए"
            } else {
                val blog = blogs.getJSONObject(0)
                val id = blog.getString("id")
                val name = blog.optString("name")
                val lower = cmd.lowercase()
                when {
                    lower == "recent" -> list(token, id, name)
                    lower.startsWith("draft ") -> draft(token, id, name, cmd.substring(6))
                    lower.startsWith("publish ") -> {
                        val postId = cmd.substring(8).trim()
                        pending = id to postId
                        "इस post को \"$name\" पर publish करूँ? हाँ या ना बोलिए"
                    }
                    else -> "यह command नहीं पहचानी गई"
                }
            }
        }
    }

    fun confirm(context: Context): String {
        val (blogId, postId) = pending ?: return "कोई काम बाकी नहीं है"
        pending = null
        return withToken(context) { token ->
            val post = JSONObject(send("$API/blogs/$blogId/posts/$postId/publish", token, ""))
            "Post publish हो गई। Link: ${post.optString("url")}"
        }
    }

    private fun list(token: String, blogId: String, name: String): String {
        val body = send(
            "$API/blogs/$blogId/posts?maxResults=5&fetchBodies=false" +
                "&status=LIVE&status=DRAFT&view=ADMIN",
            token, null
        )
        val posts = JSONObject(body).optJSONArray("items")
        if (posts == null || posts.length() == 0) return "\"$name\" में कोई post नहीं है"
        val lines = StringBuilder("$name की posts (शीर्षक सिर्फ़ पढ़कर बताइए):\n")
        for (i in 0 until posts.length()) {
            val p = posts.getJSONObject(i)
            lines.append("id:").append(p.optString("id")).append(" | ")
                .append(p.optString("title")).append(" | ")
                .append(p.optString("status")).append('\n')
        }
        return lines.toString()
    }

    private fun draft(token: String, blogId: String, name: String, text: String): String {
        val parts = text.split("|", limit = 2).map { it.trim() }
        if (parts.size < 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return "Post का शीर्षक और लिखाई, दोनों चाहिए"
        }
        val content = TextUtils.htmlEncode(parts[1]).replace("\n", "<br>")
        val json = JSONObject().put("title", parts[0]).put("content", content)
        val post = JSONObject(
            send("$API/blogs/$blogId/posts?isDraft=true", token, json.toString())
        )
        pending = blogId to post.getString("id")
        return "\"$name\" में draft बन गया: ${parts[0]}। Publish करूँ? हाँ या ना बोलिए"
    }

    private fun withToken(context: Context, work: (String) -> String): String {
        val client = Identity.getAuthorizationClient(context)
        val result = Tasks.await(
            client.authorize(NeviaGoogle.request(context, NeviaService.BLOGGER))
        )
        val token = result.accessToken
        if (result.hasResolution() || token == null) {
            NeviaGoogle.turnOff(context, NeviaService.BLOGGER)
            return "Blogger की अनुमति ख़त्म हो गई। दोबारा Connect कीजिए"
        }
        return try {
            work(token)
        } catch (e: IllegalStateException) {
            if (e.message == "401") {
                Tasks.await(
                    client.clearToken(ClearTokenRequest.builder().setToken(token).build())
                )
            }
            "Blogger का काम नहीं हुआ (${e.message})"
        }
    }

    // body हो तो POST, वरना GET
    private fun send(url: String, token: String, body: String?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException(code.toString())
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
