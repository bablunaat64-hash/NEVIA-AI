package com.rupnath.nevia

import android.content.Context

// सिर्फ़ Live की आवाज़ के लिए जगाने वाले शब्द, Chat में लिखने पर लागू नहीं
object NeviaWake {
    private const val AWAKE_MS = 60_000L

    @Volatile
    private var until = 0L
    private val heard = StringBuilder()

    // आख़िरी बार कब कुछ बोला या किया गया, service का 35 सेकंड वाला timer इसे देखता है
    @Volatile
    var lastActivity = 0L
        private set

    private val words = listOf(
        "सुनो", "suno",
        "मेरा एक काम करो", "मेरा काम करो", "मेरा काम करना",
        "mera ek kaam karo", "mera kaam karo", "mera kaam karna"
    )

    private val byeWords = listOf(
        "बाद में बात करते", "baad mein baat karte", "baad me baat karte",
        "अभी रुक जाओ", "abhi ruk jao", "बंद हो जाओ", "band ho jao",
        "डीएक्टिवेट", "deactivate"
    )

    // बंद होने वाली बात सुनते ही service को बताते हैं
    @Volatile
    var onBye: (() -> Unit)? = null
    private val recent = StringBuilder()

    private fun checkBye(piece: String) {
        recent.append(piece.lowercase())
        if (recent.length > 60) recent.delete(0, recent.length - 60)
        if (byeWords.any { recent.contains(it) }) {
            recent.clear()
            onBye?.invoke()
        }
    }

    fun touch() {
        lastActivity = System.currentTimeMillis()
    }

    // पुराने "सुनो" वाले शब्द हटा दिए गए हैं, अब wake word ही जगाता है
    fun needed(context: Context): Boolean = false

    fun isAwake(context: Context): Boolean =
        !needed(context) || System.currentTimeMillis() < until

    // बोली हुई बात के टुकड़े यहाँ आते हैं, true मतलब NEVIA जागी है
    @Synchronized
    fun hear(context: Context, piece: String): Boolean {
        touch()
        checkBye(piece)
        if (!needed(context)) return true
        if (System.currentTimeMillis() < until) {
            keepAwake()
            return true
        }
        heard.append(piece)
        if (heard.length > 120) heard.delete(0, heard.length - 120)
        val text = " " + heard.toString().lowercase()
            .replace(Regex("[\\p{P}\\p{S}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim() + " "
        if (words.any { text.contains(" $it ") }) {
            keepAwake()
            heard.clear()
            return true
        }
        return false
    }

    // हर नई बात से 1 मिनट दोबारा शुरू
    fun keepAwake() {
        touch()
        until = System.currentTimeMillis() + AWAKE_MS
    }

    @Synchronized
    fun sleep() {
        until = 0L
        heard.clear()
        recent.clear()
    }
}
