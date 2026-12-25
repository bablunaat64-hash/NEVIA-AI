package com.rupnath.nevia

import android.content.Context
import org.json.JSONException
import org.json.JSONObject

// सफल रास्ते याद रखते हैं, ताकि अगली बार Gemini से कम पूछना पड़े
// लिखा गया text कभी save नहीं होता
object NeviaRecipes {
    private const val PREFS = "nevia_recipes"
    private const val MAX = 150

    class Recipe(val action: String, val viewId: String, val label: String)

    // screen की पहचान buttons के ID से, बदलते text से नहीं
    private fun key(screen: NeviaSnapshot, intent: String): String {
        val ids = screen.nodes.map { it.viewId }.filter { it.isNotEmpty() }
            .distinct().sorted().joinToString(",")
        val words = intent.lowercase().trim().replace(Regex("\\s+"), " ")
        return "${screen.packageName}|${ids.hashCode()}|$words"
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, screen: NeviaSnapshot, intent: String, action: String, node: NeviaNode) {
        // पहचान न हो, या password या छिपा हुआ नंबर हो तो याद नहीं रखते
        if (node.password || node.label.contains("******")) return
        if (node.viewId.isEmpty() && node.label.isEmpty()) return
        val store = prefs(context)
        if (store.all.size >= MAX) store.edit().clear().apply()
        val value = JSONObject()
            .put("action", action)
            .put("viewId", node.viewId)
            .put("label", node.label.take(80))
        store.edit().putString(key(screen, intent), value.toString()).apply()
    }

    fun find(context: Context, screen: NeviaSnapshot, intent: String): Recipe? {
        val saved = prefs(context).getString(key(screen, intent), null) ?: return null
        return try {
            val value = JSONObject(saved)
            Recipe(value.getString("action"), value.optString("viewId"), value.optString("label"))
        } catch (e: JSONException) {
            null
        }
    }

    // याद किया रास्ता काम न करे तो हटा देते हैं
    fun forget(context: Context, screen: NeviaSnapshot, intent: String) {
        prefs(context).edit().remove(key(screen, intent)).apply()
    }
}
