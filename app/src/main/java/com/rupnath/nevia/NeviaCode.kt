package com.rupnath.nevia

import android.app.KeyguardManager
import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import java.util.Locale

// lock का तरीका याद रखना, सीक्रेट कोड जाँचना और NEVIA की आवाज़ बजाना
object NeviaCode {

    private const val PREFS = "nevia_code"
    private const val MAX = 3
    private const val SILENT = "ऐप ने अपनी आवाज़ में बता दिया है। आप कुछ मत बोलिए"
    private const val SAY = "सिर्फ़ यही लाइन बोलिए, और कुछ नहीं: "

    // लॉक फ़ोन पर कोड पूछने के जवाब
    private val replies = listOf(
        "यह राज़ सिर्फ़ मेरे और मेरे बॉस के बीच है। बॉस को पूछने की ज़रूरत नहीं पड़ती।",
        "अच्छी कोशिश थी! पर कोड मैं नहीं बताने वाली।",
        "आप कोड मुझसे पूछ रहे हैं? मुझे शक है कि आप मेरे बॉस नहीं हैं।"
    )

    // लॉक फ़ोन पर सिर्फ़ ये command चलेंगी
    private val safe = setOf(
        "time now", "date now", "weekday now", "month now", "year now", "full date time",
        "battery", "device info", "phone lock", "phone unlock",
        "code question", "lock code question"
    )

    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null

    // समय वाला lock हुआ
    fun markTimed(context: Context) {
        clear(context)
        prefs(context).edit().putBoolean("timed", true).apply()
    }

    // सीधा "लॉक करो"
    fun lock(context: Context): String {
        // पहले से समय वाला lock लगा हो तो कोड की शर्त नहीं हटेगी
        if (!(timed(context) && locked(context))) clear(context)
        return NeviaUnlock.lock(context).message
    }

    // "अनलॉक करो"
    fun unlock(context: Context, onDone: (String) -> Unit) {
        if (!locked(context)) {
            clear(context)
            return onDone("फ़ोन पहले से खुला है")
        }
        if (!timed(context)) return open(context, onDone)
        prefs(context).edit().putBoolean("waiting", true).apply()
        if (wrong(context) >= MAX) play(context, "locked_out", "फ़ोन लॉक ही रहेगा")
        else play(context, "ask_code", "बॉस, अनलॉक करने के लिए सीक्रेट कोड बताइए")
        onDone(SILENT)
    }

    // क्या अभी सिर्फ़ कोड का इंतज़ार है
    fun waiting(context: Context): Boolean {
        if (!prefs(context).getBoolean("waiting", false)) return false
        if (locked(context) && timed(context)) return true
        // PIN या fingerprint से खुल गया
        clear(context)
        return false
    }

    // क्या ऐप की अपनी आवाज़ अभी बज रही है
    fun speaking(): Boolean = player?.isPlaying == true

    // लॉक फ़ोन पर यह command चल सकती है या नहीं
    fun allowed(context: Context, command: String): Boolean =
        !locked(context) || command.trim().lowercase() in safe

    // किसी ने कोड के बारे में पूछा
    fun codeQuestion(context: Context, lockCode: Boolean): String {
        if (!locked(context)) {
            return SAY + if (lockCode) "बॉस, वह कोड मैं बोलकर नहीं बताती।"
            else "बॉस, आप किस कोड के बारे में पूछ रहे हैं?"
        }
        val turn = prefs(context).getInt("turn", 0)
        prefs(context).edit().putInt("turn", turn + 1).apply()
        return SAY + replies[turn % replies.size]
    }

    // बोला गया कोड जाँचो
    fun check(context: Context, said: String, onDone: (String) -> Unit) {
        if (!locked(context) || !timed(context)) return unlock(context, onDone)
        if (wrong(context) >= MAX) {
            play(context, "locked_out", "फ़ोन लॉक ही रहेगा")
            return onDone(SILENT)
        }
        if (matches(said)) return open(context, onDone)

        val count = wrong(context) + 1
        prefs(context).edit().putInt("wrong", count).apply()
        if (count >= MAX) play(context, "locked_out", "आप मेरे बॉस नहीं लगते")
        else play(context, "wrong_code", "कोड गलत है, बॉस")
        onDone(SILENT)
    }

    private fun open(context: Context, onDone: (String) -> Unit) {
        NeviaUnlock.unlock(context) { result ->
            if (result.ok) {
                clear(context)
                play(context, "unlocked", "बॉस, आपका फ़ोन अनलॉक हो गया है")
                onDone(SILENT)
            } else {
                onDone(result.message)
            }
        }
    }

    // res/raw की audio बजाओ, न मिले तो फ़ोन की आवाज़
    fun play(context: Context, name: String, fallback: String) {
        val app = context.applicationContext
        player?.release()
        player = null
        val id = app.resources.getIdentifier(name, "raw", app.packageName)
        if (id != 0) {
            player = MediaPlayer.create(app, id)
            player?.start()
            return
        }
        tts?.shutdown()
        tts = TextToSpeech(app) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                tts?.speak(fallback, TextToSpeech.QUEUE_FLUSH, null, "nevia")
            }
        }
    }

    // थोड़ी गलती चलेगी (3 अक्षर तक)
    private fun matches(said: String): Boolean {
        val text = said.lowercase().filter {
            it.isLetter() || it.category == CharCategory.NON_SPACING_MARK ||
                it.category == CharCategory.COMBINING_SPACING_MARK
        }
        return listOf("खुलजाओसिमसिम", "khuljaosimsim").any { distance(text, it) <= 3 }
    }

    private fun distance(a: String, b: String): Int {
        var last = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val now = IntArray(b.length + 1)
            now[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                now[j] = minOf(now[j - 1] + 1, last[j] + 1, last[j - 1] + cost)
            }
            last = now
        }
        return last[b.length]
    }

    private fun clear(context: Context) {
        prefs(context).edit()
            .putBoolean("timed", false)
            .putBoolean("waiting", false)
            .putInt("wrong", 0)
            .putInt("turn", 0)
            .apply()
    }

    private fun timed(context: Context) = prefs(context).getBoolean("timed", false)

    private fun wrong(context: Context) = prefs(context).getInt("wrong", 0)

    private fun locked(context: Context) =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
