package com.rupnath.nevia

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** एक याद रखी बात */
data class MemoryItem(val id: Long, val text: String)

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
                    MemoryItem(item.getLong("id"), item.getString("text"))
                }
            )
        } catch (e: Exception) {
            MemoryData()
        }
    }

    fun save(context: Context, data: MemoryData) {
        val list = JSONArray()
        data.items.forEach {
            list.put(JSONObject().put("id", it.id).put("text", it.text))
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

    /** Gemini को भेजने वाला text; यादें बंद हों तो खाली */
    fun prompt(context: Context): String {
        val data = load(context)
        if (!data.enabled) return ""
        return buildString {
            appendLine("User के बारे में याद रखी बातें (ज़रूरत हो तभी इस्तेमाल करें):")
            if (data.name.isNotBlank()) appendLine("नाम: ${data.name}")
            if (data.callMe.isNotBlank()) appendLine("इन्हें इस नाम से बुलाएँ: ${data.callMe}")
            if (data.language.isNotBlank()) appendLine("पसंद की भाषा: ${data.language}")
            if (data.likes.isNotBlank()) appendLine("पसंद: ${data.likes}")
            data.items.forEach { appendLine("- ${it.text}") }
        }
    }
}
