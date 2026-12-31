package com.rupnath.nevia

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** एक याद रखी बात; due = "YYYY-MM-DD" या खाली */
data class MemoryItem(
    val id: Long,
    val text: String,
    val due: String = "",
    val yearly: Boolean = false
)

/** Yaadein screen का पूरा data */
data class MemoryData(
    val enabled: Boolean = true,
    val name: String = "",
    val callMe: String = "Boss",
    val language: String = "हिंदी",
    val likes: String = "",
    val items: List<MemoryItem> = emptyList()
)

/** यादें फ़ोन में encrypt होकर सेव होती हैं */
object NeviaMemory {
    private const val SLOT = "memory"

    const val HINT =
        "Use when the user asks you to remember or forget something. Exactly one of: " +
            "'save <text>', 'date <YYYY-MM-DD> | <text>' for a one time date, " +
            "'yearly <YYYY-MM-DD> | <text>' for birthdays and anniversaries, " +
            "'list', 'delete <number>'. Write the text in the user's own words and language, " +
            "and never write words like today or tomorrow in it. " +
            "Before delete, call list and use the number from it. " +
            "Never save passwords, PINs, OTPs, secret codes or bank details. " +
            "Say it is saved or deleted only if the result says so."

    private val secret = Regex(
        "(?i)password|passcode|पासवर्ड|\\botp\\b|ओटीपी|\\bcvv\\b|\\bpin\\b(?!\\s*code)|" +
            "पिन(?!\\s*कोड)|(lock|unlock|secret) code|(लॉक|अनलॉक|सीक्रेट|गुप्त) कोड|" +
            "account number|खाता (नंबर|संख्या)|(\\d[ -]?){12,}"
    )

    fun load(context: Context): MemoryData {
        val raw = NeviaKey.load(context, SLOT) ?: return MemoryData()
        return try {
            val json = JSONObject(raw)
            val list = json.optJSONArray("items") ?: JSONArray()
            MemoryData(
                enabled = json.optBoolean("enabled", true),
                name = json.optString("name"),
                callMe = json.optString("callMe", "Boss"),
                language = json.optString("language", "हिंदी"),
                likes = json.optString("likes"),
                items = (0 until list.length()).map {
                    val item = list.getJSONObject(it)
                    MemoryItem(
                        item.getLong("id"),
                        item.getString("text"),
                        item.optString("due"),
                        item.optBoolean("yearly")
                    )
                }
            )
        } catch (e: Exception) {
            MemoryData()
        }
    }

    fun save(context: Context, data: MemoryData) {
        val list = JSONArray()
        data.items.forEach {
            list.put(
                JSONObject().put("id", it.id).put("text", it.text)
                    .put("due", it.due).put("yearly", it.yearly)
            )
        }
        val json = JSONObject()
            .put("enabled", data.enabled)
            .put("name", data.name)
            .put("callMe", data.callMe)
            .put("language", data.language)
            .put("likes", data.likes)
            .put("items", list)
        NeviaKey.save(context, json.toString(), SLOT)
    }

    /** Live का memory tool */
    fun run(context: Context, command: String): String {
        val data = load(context)
        if (!data.enabled) return "यादें बंद हैं, कुछ सेव या बदला नहीं गया"
        val clean = command.trim()
        val word = clean.substringBefore(' ').lowercase()
        val rest = clean.substringAfter(' ', "").trim()
        return when (word) {
            "save" -> add(context, data, rest, "", false)
            "date", "yearly" -> {
                val due = rest.substringBefore('|').trim()
                val text = rest.substringAfter('|', "").trim()
                if (runCatching { LocalDate.parse(due) }.isFailure) "तारीख समझ नहीं आई, सेव नहीं हुआ"
                else add(context, data, text, due, word == "yearly")
            }
            "list" ->
                if (data.items.isEmpty()) "अभी कोई याद नहीं"
                else data.items.mapIndexed { i, item -> "${i + 1}. ${item.text} ${item.due}" }
                    .joinToString("\n")
            "delete" -> {
                val index = (rest.toIntOrNull() ?: 0) - 1
                val item = data.items.getOrNull(index) ?: return "वह याद नहीं मिली"
                save(context, data.copy(items = data.items.filter { it.id != item.id }))
                "मिटा दिया: ${item.text}"
            }
            else -> "command समझ नहीं आई, कुछ नहीं हुआ"
        }
    }

    private fun add(
        context: Context,
        data: MemoryData,
        text: String,
        due: String,
        yearly: Boolean
    ): String {
        if (text.isBlank()) return "क्या याद रखना है, यह पूछिए"
        if (secret.containsMatchIn(text)) return "यह private जानकारी है, सेव नहीं की गई"
        val last = data.items.maxOfOrNull { it.id } ?: 0L
        val id = maxOf(System.currentTimeMillis(), last + 1)
        save(context, data.copy(items = data.items + MemoryItem(id, text, due, yearly)))
        return "याद रख लिया: $text"
    }

    private fun daysLeft(item: MemoryItem, today: LocalDate): Long? = try {
        var date = LocalDate.parse(item.due)
        if (item.yearly) {
            date = date.withYear(today.year)
            if (date.isBefore(today)) date = date.plusYears(1)
        }
        ChronoUnit.DAYS.between(today, date)
    } catch (e: Exception) {
        null
    }

    /** आज या कल वाली बातें, हर एक दिन में एक बार; कुछ न हो तो खाली */
    fun reminder(context: Context): String {
        val data = load(context)
        if (!data.enabled) return ""
        val today = LocalDate.now()
        val prefs = context.getSharedPreferences("nevia_remind", Context.MODE_PRIVATE)
        val done: Set<String> =
            if (prefs.getString("day", "") == today.toString())
                prefs.getStringSet("ids", null).orEmpty()
            else emptySet()
        val lines = mutableListOf<String>()
        val told = mutableSetOf<String>()
        data.items.forEach { item ->
            val left = daysLeft(item, today) ?: return@forEach
            val key = item.id.toString()
            if (left !in 0L..1L || key in done) return@forEach
            lines.add((if (left == 0L) "आज: " else "कल: ") + item.text)
            told.add(key)
        }
        if (lines.isEmpty()) return ""
        prefs.edit().putString("day", today.toString()).putStringSet("ids", done + told).apply()
        return "ऐप का संदेश: अभी खुद Boss को याद दिलाइए कि उन्होंने यह याद दिलाने को कहा था, " +
            "और पूछिए कि याद है ना:\n" + lines.joinToString("\n")
    }

    /** Gemini को भेजने वाला text; यादें बंद हों तो खाली */
    fun prompt(context: Context): String {
        val data = load(context)
        if (!data.enabled) return ""
        return buildString {
            appendLine("User के बारे में याद रखी बातें (ज़रूरत हो तभी इस्तेमाल करें):")
            appendLine(
                "ज़रूरी: 'Boss' सिर्फ़ पुकारने का शब्द है, User का नाम नहीं। " +
                    "User अपना नाम पूछें तो नीचे लिखी बातों में से उनका असली नाम बताएँ। " +
                    "असली नाम कहीं न लिखा हो तो कहें कि नाम अभी याद नहीं है।"
            )
            if (data.name.isNotBlank()) appendLine("नाम: ${data.name}")
            if (data.callMe.isNotBlank()) appendLine("इन्हें पुकारें (यह असली नाम नहीं है): ${data.callMe}")
            if (data.language.isNotBlank()) appendLine("पसंद की भाषा: ${data.language}")
            if (data.likes.isNotBlank()) appendLine("पसंद: ${data.likes}")
            data.items.forEach { appendLine("- ${it.text} ${it.due}") }
        }
    }
}
