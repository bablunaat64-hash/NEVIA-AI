package com.rupnath.nevia

import android.app.KeyguardManager
import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import java.text.Normalizer
import java.util.Locale

// सीक्रेट कोड जाँचना और NEVIA की आवाज़ बजाना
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

    // बोले गए अंक: हर पंक्ति में 0 से 9 तक के शब्द
    private val numbers: Map<String, String> = listOf(
        "zero जीरो शून्य सिफर",
        "one वन एक",
        "two टू दो",
        "three थ्री तीन",
        "four फोर चार",
        "five फाइव पांच पाँच",
        "six सिक्स छह छः छे",
        "seven सेवन सात",
        "eight एट आठ",
        "nine नाइन नौ"
    ).flatMapIndexed { digit, row ->
        row.split(" ").map { plain(it) to digit.toString() }
    }.toMap()

    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null

    // समय वाला lock हुआ: निशान लगाओ कि यह टाइमर का lock है
    fun markTimed(context: Context) {
        clear(context)
        prefs(context).edit().putBoolean("timed", true).apply()
    }

    // सीधा "लॉक करो" (आवाज़ से): यह टाइमर वाला lock नहीं है
    fun lock(context: Context): String {
        // लॉक फ़ोन पर दोबारा "लॉक करो" से कोशिशें वापस नहीं मिलेंगी
        if (!locked(context)) clear(context)
        prefs(context).edit().putBoolean("timed", false).apply()
        return NeviaUnlock.lock(context).message
    }

    // "अनलॉक करो"
    fun unlock(context: Context, onDone: (String) -> Unit) {
        if (!locked(context)) {
            clear(context)
            return onDone("फ़ोन पहले से खुला है")
        }
        // सीधे lock वाला फ़ोन: सीक्रेट कोड नहीं माँगना, सीधे PIN/Pattern से खोलना
        if (!timed(context)) {
            return open(context, onDone)
        }
        // टाइमर वाला lock: हर बार कोड पूछेंगे
        // कोड सेव ही न हो तो आवाज़ से नहीं खुलेगा
        if (saved(context).isEmpty()) {
            clear(context)
            play(context, "no_code", "पहले ऐप में अपना सीक्रेट कोड सेव कीजिए")
            return onDone(SILENT)
        }
        prefs(context).edit().putBoolean("waiting", true).apply()
        if (wrong(context) >= MAX) play(context, "locked_out", "फ़ोन लॉक ही रहेगा")
        else play(context, "ask_code", "बॉस, अनलॉक करने के लिए सीक्रेट कोड बताइए")
        onDone(SILENT)
    }

    // क्या अभी सिर्फ़ कोड का इंतज़ार है
    fun waiting(context: Context): Boolean {
        // फ़ोन खुला है तो टाइमर वाला निशान भी हटाओ
        if (!locked(context) && timed(context)) clear(context)
        if (!prefs(context).getBoolean("waiting", false)) return false
        if (locked(context)) return true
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
        if (!locked(context)) return unlock(context, onDone)
        if (wrong(context) >= MAX) {
            play(context, "locked_out", "फ़ोन लॉक ही रहेगा")
            return onDone(SILENT)
        }
        if (matches(context, said)) return open(context, onDone)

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

    // नुक़्ता हटाकर एक जैसा रूप
    private fun plain(text: String) =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace("\u093C", "")

    // कोड का मिलाने वाला रूप: अक्षर, मात्रा और अंक; बोले गए अंक भी अंक बनते हैं
    fun normal(value: String): String =
        plain(value)
            .split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
            .joinToString("") { word -> numbers[word] ?: word }
            .map { if (it.isDigit()) Character.digit(it, 10).toString() else it.toString() }
            .joinToString("")

    private fun saved(context: Context) =
        normal(NeviaKey.load(context, "secret_code").orEmpty())

    // 8 से छोटा कोड पूरा सही चाहिए, लंबे में थोड़ी गलती चलेगी
    private fun matches(context: Context, said: String): Boolean {
        val code = saved(context)
        if (code.isEmpty()) return false
        val slack = if (code.length < 8) 0 else minOf(3, code.length / 4)
        return distance(normal(said), code) <= slack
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
            .putBoolean("waiting", false)
            .putBoolean("timed", false)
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
