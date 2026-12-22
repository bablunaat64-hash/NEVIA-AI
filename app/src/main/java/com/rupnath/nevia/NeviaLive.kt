package com.rupnath.nevia

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import okhttp3.*
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class NeviaLive(
    private val context: Context,
    private val onState: (NeviaState) -> Unit,
    private val onError: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = NeviaAudio(context.applicationContext)
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()

    @Volatile
    private var socket: WebSocket? = null

    fun start(apiKey: String) {
        stop()
        val url = "wss://generativelanguage.googleapis.com/ws/" +
            "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setup())
            }

            override fun onMessage(webSocket: WebSocket, text: String) = handle(webSocket, text)

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) =
                handle(webSocket, bytes.utf8())

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) =
                fail(webSocket, "Live बंद हुआ ($code) ${reason.take(120)}")

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                fail(webSocket, "Live connection टूटा. Internet और key check कीजिए")
        })
    }

    fun stop() {
        val old = socket
        socket = null
        old?.close(1000, null)
        audio.stop()
    }

    private fun setup(): String {
        val voice = JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Aoede"))
        val config = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put("speechConfig", JSONObject().put("voiceConfig", voice))
        val prompt = "You are NEVIA, a warm, soft, slightly playful female AI assistant. " +
            "Call the user Boss. Speak natural Indian Hindi, Hinglish or English, matching the user. " +
            "Keep replies short. You are an AI, never claim to be human. " +
            "For phone tasks call phone_command, and say a task is done only if its result says so. " +
            "Do not call it for questions about how to do something."
        val instruction = JSONObject()
            .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        return JSONObject().put(
            "setup",
            JSONObject()
                .put("model", "models/gemini-3.8-live")
                .put("generationConfig", config)
                .put("systemInstruction", instruction)
                .put("tools", tools())
        ).toString()
    }

    private fun tools(): JSONArray {
        val rules = "Write the command in Roman letters in exactly one of these forms: " +
            "'open <app name>', 'open settings', 'open camera', 'torch on', 'torch off', " +
            "'volume badhao', 'volume kam', 'gaana play', 'gaana pause', 'gaana next', " +
            "'battery', 'call <digits>', 'timer <number> second|minute|ghante', " +
            "'alarm lagao <h:mm> subah|dopahar|shaam|raat'. " +
            "If the alarm time of day is unclear, ask the user first."
        val command = JSONObject().put("type", "STRING").put("description", rules)
        val parameters = JSONObject()
            .put("type", "OBJECT")
            .put("properties", JSONObject().put("command", command))
            .put("required", JSONArray().put("command"))
        val function = JSONObject()
            .put("name", "phone_command")
            .put("description", "Runs one action on the user's Android phone")
            .put("behavior", "BLOCKING")
            .put("parameters", parameters)
        return JSONArray().put(
            JSONObject().put("functionDeclarations", JSONArray().put(function))
        )
    }

    private fun handle(ws: WebSocket, text: String) {
        if (ws !== socket) return
        try {
            val data = JSONObject(text)
            if (data.has("setupComplete")) main.post { startAudio(ws) }
            data.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
                main.post { runTools(ws, calls) }
            }
            val content = data.optJSONObject("serverContent") ?: return
            if (content.optBoolean("interrupted")) {
                audio.flush()
                main.post { if (ws === socket) onState(NeviaState.Listening) }
            }
            val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
            for (i in 0 until parts.length()) {
                val sound = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                audio.play(Base64.decode(sound.getString("data"), Base64.DEFAULT))
            }
        } catch (e: Exception) {
            fail(ws, "Live का जवाब समझ नहीं आया")
        }
    }

    private fun runTools(ws: WebSocket, calls: JSONArray) {
        val responses = JSONArray()
        for (i in 0 until calls.length()) {
            if (ws !== socket) return
            val call = calls.getJSONObject(i)
            val command = call.optJSONObject("args")?.optString("command").orEmpty()
            val result = NeviaActions.run(context, command)
                ?: "यह command नहीं पहचानी गई, काम नहीं हुआ"
            responses.put(
                JSONObject()
                    .put("id", call.optString("id"))
                    .put("name", call.optString("name"))
                    .put("response", JSONObject().put("result", result))
            )
        }
        val body = JSONObject().put("functionResponses", responses)
        ws.send(JSONObject().put("toolResponse", body).toString())
    }

    private fun startAudio(ws: WebSocket) {
        if (ws !== socket) return
        val started = audio.start(
            onMic = { chunk -> sendAudio(ws, chunk) },
            onSpeaking = { speaking ->
                main.post {
                    if (ws === socket) {
                        onState(if (speaking) NeviaState.Speaking else NeviaState.Listening)
                    }
                }
            }
        )
        if (started) onState(NeviaState.Listening) else fail(ws, "Mic शुरू नहीं हो पाया")
    }

    private fun sendAudio(ws: WebSocket, chunk: ByteArray) {
        if (ws !== socket || ws.queueSize() > 200_000) return
        val blob = JSONObject()
            .put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
            .put("mimeType", "audio/pcm;rate=16000")
        ws.send(JSONObject().put("realtimeInput", JSONObject().put("audio", blob)).toString())
    }

    // अपने आप reconnect नहीं करते, ताकि loop न बने
    private fun fail(ws: WebSocket, message: String) {
        main.post {
            if (ws !== socket) return@post
            stop()
            onError(message)
        }
    }
}
