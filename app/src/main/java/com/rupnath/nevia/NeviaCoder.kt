package com.rupnath.nevia

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Create की बातचीत का एक message
data class CreateMessage(
    val fromUser: Boolean,
    val text: String,
    val time: Long = System.currentTimeMillis(),
    val files: List<String> = emptyList(),   // भरी हो तो Result Card दिखेगा
    val features: List<String> = emptyList(),
    val error: String = ""                   // भरा हो तो "दोबारा बनाएँ"
)

// Create section का दिमाग। Project की files और बातचीत यहाँ याद रहती हैं।
object NeviaCoder {
    private const val RULES =
        "You are NEVIA's coding assistant. You build or fix websites and Android apps, " +
            "and answer questions about them. Always reply in simple Hindi unless the " +
            "user asks for another language.\n" +
            "If the user only asks a question, answer it in normal Markdown and do not " +
            "output any file block.\n" +
            "If the user asks you to build or change something, first write one or two " +
            "short sentences, then output every file you create or change, complete, " +
            "in exactly this format without code fences:\n" +
            "<<<FILE index.html>>>\n(full file content)\n<<<END>>>\n" +
            "After the files, list up to 4 main features, one short line each:\n" +
            "<<<FEATURES>>>\nHero Section\n<<<END>>>\n" +
            "Never shorten code with placeholders. Do not touch unrelated code. For " +
            "websites use flat file names such as index.html, style.css and script.js. " +
            "Never put API keys or passwords in code. Mention anything unfinished.\n" +
            "When building a new website, use exactly what the user asked for, such as " +
            "colors, sections and name. For anything the user did not say, choose a good " +
            "design yourself and do not ask questions first. Make it mobile-friendly. " +
            "Add only useful things, with no unnecessary extras. " +
            "If the shop name, prices, phone number, address or other real details were " +
            "not given, write clearly marked sample text, for example 'नमूना नाम', " +
            "so the user can change it later. Never present invented details as real."

    private class Reply(
        val text: String,
        val files: Map<String, String>,
        val features: List<String>,
        val building: Boolean,
        val open: Boolean
    )

    private val main = Handler(Looper.getMainLooper())
    private val project = linkedMapOf<String, String>()
    private val requests = mutableListOf<String>()
    private val chat = mutableListOf<CreateMessage>()
    private var store: SharedPreferences? = null
    @Volatile private var generation = 0

    fun files(): Map<String, String> = LinkedHashMap(project)

    fun history(): List<String> = requests.toList()

    fun messages(): List<CreateMessage> = chat.toList()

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

            val talk = saved.optJSONArray("chat")
            if (talk == null) {
                requests.forEach { chat.add(CreateMessage(true, it)) }
            } else {
                for (i in 0 until talk.length()) {
                    val m = talk.getJSONObject(i)
                    chat.add(
                        CreateMessage(
                            m.getBoolean("user"), m.getString("text"), m.getLong("time"),
                            strings(m.optJSONArray("files")),
                            strings(m.optJSONArray("features")),
                            m.optString("error")
                        )
                    )
                }
            }
        } catch (e: JSONException) {
            project.clear()
            requests.clear()
            chat.clear()
        }
    }

    private fun strings(array: JSONArray?): List<String> =
        List(array?.length() ?: 0) { array!!.getString(it) }

    private fun keep() {
        val files = JSONArray()
        project.forEach { (name, code) ->
            files.put(JSONObject().put("name", name).put("content", code))
        }
        val asked = JSONArray()
        requests.takeLast(10).forEach { asked.put(it) }
        val talk = JSONArray()
        chat.takeLast(40).forEach {
            talk.put(
                JSONObject()
                    .put("user", it.fromUser).put("text", it.text).put("time", it.time)
                    .put("files", JSONArray(it.files))
                    .put("features", JSONArray(it.features))
                    .put("error", it.error)
            )
        }
        val saved = JSONObject().put("files", files).put("requests", asked).put("chat", talk)
        store?.edit()?.putString("project", saved.toString())?.apply()
    }

    fun reset() {
        generation++
        project.clear()
        requests.clear()
        chat.clear()
        store?.edit()?.remove("project")?.apply()
    }

    // अधूरा जवाब और उसका सवाल हटाकर सवाल लौटाता है
    fun dropFailed(): String? {
        if (chat.lastOrNull()?.error.isNullOrEmpty()) return null
        chat.removeAt(chat.lastIndex)
        val question = chat.lastOrNull()?.takeIf { it.fromUser } ?: return null
        chat.removeAt(chat.lastIndex)
        keep()
        return question.text
    }

    // "फिर से बनाओ": आख़िरी जवाब और सवाल हटाकर सवाल लौटाता है
    fun dropLast(): String? {
        val answer = chat.lastOrNull()?.takeIf { !it.fromUser } ?: return null
        val question = chat.getOrNull(chat.lastIndex - 1)?.takeIf { it.fromUser } ?: return null
        chat.removeAt(chat.lastIndex)
        chat.removeAt(chat.lastIndex)
        if (answer.files.isNotEmpty() && requests.lastOrNull() == question.text) {
            requests.removeAt(requests.lastIndex)
        }
        keep()
        return question.text
    }

    fun send(
        apiKey: String,
        instruction: String,
        image: ByteArray?,
        imageType: String,
        onText: (text: String, building: Boolean) -> Unit,
        onDone: (CreateMessage) -> Unit,
        onError: (CreateMessage) -> Unit
    ) {
        val body = body(instruction, image, imageType)
        val started = generation
        chat.add(CreateMessage(true, instruction))
        keep()

        fun finish(answer: CreateMessage, updates: Map<String, String>) {
            main.post {
                if (started != generation) return@post
                if (updates.isNotEmpty()) {
                    project.putAll(updates)
                    requests.add(instruction)
                }
                chat.add(answer)
                keep()
                if (answer.error.isEmpty()) onDone(answer) else onError(answer)
            }
        }

        Thread {
            try {
                val raw = NeviaStream.run(apiKey, body, { started != generation }) {
                    val now = parse(it)
                    main.post {
                        if (started == generation) onText(now.text, now.building)
                    }
                }
                val reply = parse(raw)
                if (reply.open) throw NeviaStream.Failure("Code अधूरा आया", raw)
                finish(
                    CreateMessage(
                        false, reply.text,
                        files = reply.files.keys.toList(), features = reply.features
                    ),
                    reply.files
                )
            } catch (e: NeviaStream.Failure) {
                // अधूरा code पुरानी files पर नहीं लिखते
                finish(
                    CreateMessage(false, parse(e.partial).text, error = e.message.orEmpty()),
                    emptyMap()
                )
            } catch (e: Exception) {
                finish(CreateMessage(false, "", error = "Code नहीं बन पाया"), emptyMap())
            }
        }.start()
    }

    // पुरानी CreateScreen के लिए, ताकि अभी build न टूटे
    fun ask(
        apiKey: String,
        instruction: String,
        image: ByteArray?,
        imageType: String,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) = send(
        apiKey, instruction, image, imageType,
        { _, _ -> }, { onDone(it.text) }, { onError(it.error) }
    )

    // जवाब में से बातचीत, files और features अलग करता है
    private fun parse(raw: String): Reply {
        val text = StringBuilder()
        val files = linkedMapOf<String, String>()
        val features = mutableListOf<String>()
        val block = StringBuilder()
        var name: String? = null
        var listing = false
        var building = false
        val lines = raw.split('\n')

        lines.forEachIndexed { index, line ->
            val t = line.trim()
            val file = name
            // आधा आया हुआ निशान screen पर नहीं दिखाते
            val half = index == lines.lastIndex && t.startsWith("<") &&
                ("<<<FILE ".startsWith(t) || "<<<FEATURES>>>".startsWith(t))
            when {
                file != null ->
                    if (t == "<<<END>>>") {
                        files[file] = block.toString()
                        name = null
                    } else block.append(line).append('\n')
                listing ->
                    if (t == "<<<END>>>") listing = false
                    else if (t.isNotEmpty() && !t.startsWith("<")) {
                        features.add(t.removePrefix("-").trim())
                    }
                t.startsWith("<<<FILE ") -> {
                    name = t.removePrefix("<<<FILE ").substringBefore(">>>").trim()
                    block.clear()
                    building = true
                }
                t == "<<<FEATURES>>>" -> listing = true
                !half -> text.append(line).append('\n')
            }
        }
        return Reply(text.toString().trim(), files, features, building, name != null)
    }

    private fun text(value: String) = JSONObject().put("text", value)

    // हर बार पूरा project भेजते हैं, ताकि model बदलने पर भी संदर्भ रहे
    private fun body(instruction: String, image: ByteArray?, imageType: String): String {
        val prompt = StringBuilder()
        if (chat.isNotEmpty()) {
            prompt.append("Earlier conversation:\n")
            chat.takeLast(10).forEach {
                prompt.append(if (it.fromUser) "User: " else "NEVIA: ")
                    .append(it.text.take(1500)).append('\n')
            }
        }
        project.forEach { (name, code) ->
            prompt.append("\n=== FILE: ").append(name).append(" ===\n").append(code).append('\n')
        }
        prompt.append("\nNew message: ").append(instruction)

        val parts = JSONArray().put(text(prompt.toString()))
        if (image != null) {
            val data = JSONObject()
                .put("mimeType", imageType)
                .put("data", Base64.encodeToString(image, Base64.NO_WRAP))
            parts.put(JSONObject().put("inlineData", data))
        }

        return JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(text(RULES))))
            .put(
                "contents",
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            )
            .toString()
    }
}
