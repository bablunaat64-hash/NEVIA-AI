package com.rupnath.nevia

import android.content.Context
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Tasks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

// Google Meet: Calendar में meeting और उसका Meet link ("हाँ" के बाद ही)
// prepare() और confirm() को background thread से ही बुलाना है
object NeviaMeet {
    private const val EVENTS =
        "https://www.googleapis.com/calendar/v3/calendars/primary/events"

    private data class Meeting(val title: String, val start: LocalDateTime, val minutes: Long)

    private var pending: Meeting? = null

    val waiting: Boolean get() = pending != null

    fun cancel() {
        pending = null
    }

    // cmd: "create <शीर्षक> | <YYYY-MM-DD HH:mm> | <मिनट>"
    fun prepare(context: Context, cmd: String): String {
        pending = null
        if (!NeviaGoogle.connected(context, NeviaService.MEET)) {
            return "Google Meet जुड़ा नहीं है। Connected screen में Connect दबाइए"
        }
        val parts = cmd.split("|").map { it.trim() }
        if (!cmd.lowercase().startsWith("create ") || parts.size < 2) {
            return "Meeting का नाम और तारीख़-समय चाहिए"
        }
        val title = parts[0].substring(7).trim().ifEmpty { "Meeting" }
        val start = try {
            LocalDateTime.parse(parts[1].replace(" ", "T"))
        } catch (e: Exception) {
            return "तारीख़-समय ऐसा लिखिए: 2026-12-29 16:30"
        }
        if (start.isBefore(LocalDateTime.now())) return "यह समय निकल चुका है"
        val minutes = parts.getOrNull(2)?.toLongOrNull()?.takeIf { it > 0 } ?: 60L
        pending = Meeting(title, start, minutes)
        val shown = start.format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))
        return "Meet meeting \"$title\", $shown से $minutes मिनट, बनाऊँ? हाँ या ना बोलिए"
    }

    fun confirm(context: Context): String {
        val meeting = pending ?: return "कोई काम बाकी नहीं है"
        pending = null
        val client = Identity.getAuthorizationClient(context)
        val result = Tasks.await(
            client.authorize(NeviaGoogle.request(context, NeviaService.MEET))
        )
        val token = result.accessToken
        if (result.hasResolution() || token == null) {
            NeviaGoogle.turnOff(context, NeviaService.MEET)
            return "Meet की अनुमति ख़त्म हो गई। दोबारा Connect कीजिए"
        }
        return try {
            create(meeting, token)
        } catch (e: IllegalStateException) {
            if (e.message == "401") {
                Tasks.await(
                    client.clearToken(ClearTokenRequest.builder().setToken(token).build())
                )
            }
            "Meeting नहीं बनी (${e.message})"
        }
    }

    private fun create(meeting: Meeting, token: String): String {
        val start = meeting.start.atZone(ZoneId.systemDefault())
        val end = start.plusMinutes(meeting.minutes)
        val meet = JSONObject()
            .put("requestId", UUID.randomUUID().toString())
            .put("conferenceSolutionKey", JSONObject().put("type", "hangoutsMeet"))
        val event = JSONObject()
            .put("summary", meeting.title)
            .put("start", JSONObject().put("dateTime", start.toOffsetDateTime().toString()))
            .put("end", JSONObject().put("dateTime", end.toOffsetDateTime().toString()))
            .put("conferenceData", JSONObject().put("createRequest", meet))

        var saved = JSONObject(send("$EVENTS?conferenceDataVersion=1", token, event.toString()))
        var link = saved.optString("hangoutLink")
        // link कभी-कभी थोड़ी देर से बनता है
        if (link.isEmpty()) {
            Thread.sleep(2000)
            try {
                saved = JSONObject(send("$EVENTS/${saved.optString("id")}", token, null))
                link = saved.optString("hangoutLink")
            } catch (e: Exception) {
                // meeting बन चुकी है, सिर्फ़ link दोबारा नहीं पढ़ा गया
            }
        }
        return if (link.isEmpty()) {
            "Meeting Calendar में बन गई, पर Meet link अभी नहीं मिला"
        } else {
            "Meeting बन गई। Meet link: $link"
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
