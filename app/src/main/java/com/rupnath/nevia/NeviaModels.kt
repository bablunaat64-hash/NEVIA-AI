package com.rupnath.nevia

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

// सारे model ID एक ही जगह। क्रम = प्राथमिकता।
// यहाँ सिर्फ़ free tier वाले model रखें।
object NeviaModels {
    // साधारण बातचीत
    val TEXT = listOf(
        "gemini-3.5-flash-lite",
        "gemini-helium",
        "gemini-4-hydrogen",
        "gemini-3.8-flash"
    )

    // Coding और reasoning, router बनने पर इस्तेमाल होगा
    val SMART = listOf(
        "gemini-helium",
        "gemini-4-hydrogen",
        "gemini-3.8-flash"
    )

    // Live voice, अगले चरण में इस्तेमाल होगा
    val LIVE = listOf(
        "gemini-live-1",
        "gemini-4-live",
        "gemini-3.8-live"
    )

    // model -> कब तक उसे छोड़ना है
    private val cooldown = ConcurrentHashMap<String, Long>()

    // आराम कर रहे model हटाकर बाकी। सब आराम पर हों तो खाली list।
    fun ready(group: List<String>): List<String> {
        val now = SystemClock.elapsedRealtime()
        return group.filter { (cooldown[it] ?: 0L) <= now }
    }

    fun rest(model: String, seconds: Long) {
        cooldown[model] = SystemClock.elapsedRealtime() + seconds * 1000
    }
}
