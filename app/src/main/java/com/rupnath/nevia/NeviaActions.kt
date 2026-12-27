package com.rupnath.nevia

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import java.net.URLEncoder
import java.text.Normalizer

object NeviaActions {

    private const val MAPS_PACKAGE = "com.google.android.apps.maps"

    /** Phone command ho to jawab lautata hai, warna null (tab Gemini jawab dega). */
    fun run(context: Context, command: String): String? {
        val result = runInner(context, command)
        // फ़ोन का काम हुआ तो orb Executing दिखाएगा
        if (result != null) NeviaLevels.markExecuting()
        return result
    }

    private fun runInner(context: Context, command: String): String? {
        // message पहले, ताकि उसके अंदर के शब्द दूसरी command न चलाएँ
        try {
            message(context, command)?.let { return it }
        } catch (e: Exception) {
            return "Message तैयार नहीं हो पाया, Boss।"
        }

        val text = clean(command)
        val words = splitWords(text)
        fun has(vararg list: String) = list.any { clean(it) in words }

        // "कैसे" और "क्यों" वाले सवाल command नहीं हैं
        if (words.any { it in questionWords }) return null
        // battery की सलाह माँगी हो तो Gemini जवाब देगा
        if (has("battery", "बैटरी") &&
            has("bachaye", "bachane", "बचाएँ", "बचाएं", "बचाने", "tips", "tarike", "तरीके",
                "jaldi", "जल्दी", "save", "drain")
        ) {
            return null
        }

        // ---- समय पर lock: "schedule lock 10:21" या "schedule lock 30 minute baad" ----
        if (has("schedule", "शेड्यूल") && has("lock", "लॉक")) {
            return scheduleLock(context, command)
        }

        // ---- अभी का समय, तारीख, वार, महीना, साल ----
        clockAnswer(text)?.let { return it }

        return try {
            val off = has("off", "band", "बंद", "ऑफ", "bujhao", "बुझाओ", "bujha", "बुझा")
            val on = has("on", "ऑन", "chalu", "चालू", "jalao", "जलाओ", "jala", "जला")

            when {
                // ---- एक command में काम: YouTube गाना और Maps ----
                has("youtube", "यूट्यूब") &&
                    has("play", "chalao", "चलाओ", "bajao", "बजाओ", "chala", "चला") ->
                    youtubePlay(context, text)

                has("maps", "मैप", "map", "मैप्स", "navigation", "लोकेशन", "lokeshan",
                    "location", "रास्ता", "raasta", "direction", "डायरेक्शन") &&
                    !has("youtube", "यूट्यूब") ->
                    mapsNavigate(context, text)

                // ---- फ़ोन की जानकारी और usage ----
                has("usage") &&
                    has("access", "permission", "परमिशन", "इजाज़त", "kholo", "खोलो", "settings") ->
                    openUsageSettings(context)

                has("sabse", "सबसे", "most", "zyada", "ज़्यादा", "jyada", "ज्यादा") &&
                    has("app", "ऐप", "apps", "ऐप्स", "इस्तेमाल", "use", "istemal") ->
                    mostUsedApp(context, week = !has("aaj", "आज", "today", "aj"))

                has("app", "ऐप", "apps", "ऐप्स") &&
                    has("kitne", "कितने", "kaun", "कौन", "list", "सूची", "installed", "इंस्टॉल") &&
                    !has("open", "ओपन", "kholo", "खोलो", "khol", "खोल") ->
                    appsInfo(context)

                has("ram", "रैम", "model", "मॉडल", "phone", "फोन", "फ़ोन", "device", "डिवाइस") &&
                    has("kitni", "कितनी", "kaun", "कौन", "konsa", "कौनसा", "कौन सा", "info",
                        "जानकारी", "batao", "बताओ", "kya", "क्या") &&
                    !has("call", "कॉल", "message", "मैसेज", "open", "ओपन") ->
                    deviceInfo(context)

                has("torch", "टॉर्च", "flashlight", "फ्लैशलाइट") && (on || off) ->
                    torch(context, !off)

                has("volume", "वॉल्यूम", "awaaz", "awaz", "आवाज़") &&
                    has("badhao", "बढ़ाओ", "badha", "बढ़ा", "up", "increase", "tez", "तेज़") ->
                    volume(context, AudioManager.ADJUST_RAISE, "Volume बढ़ा दिया")

                has("volume", "वॉल्यूम", "awaaz", "awaz", "आवाज़") &&
                    has("kam", "कम", "down", "decrease", "dheere", "धीरे", "ghatao", "घटाओ") ->
                    volume(context, AudioManager.ADJUST_LOWER, "Volume कम कर दिया")

                has("gaana", "gana", "गाना", "गाने", "song", "music", "म्यूज़िक") &&
                    has("pause", "stop", "roko", "रोको", "band", "बंद") ->
                    media(context, KeyEvent.KEYCODE_MEDIA_PAUSE, "गाना रोकने को कहा है")

                has("gaana", "gana", "गाना", "गाने", "song", "music", "म्यूज़िक") &&
                    has("next", "agla", "अगला") ->
                    media(context, KeyEvent.KEYCODE_MEDIA_NEXT, "अगला गाना लगाने को कहा है")

                has("gaana", "gana", "गाना", "गाने", "song", "music", "म्यूज़िक") &&
                    has("play", "chalao", "चलाओ", "bajao", "बजाओ") ->
                    media(context, KeyEvent.KEYCODE_MEDIA_PLAY, "गाना चलाने को कहा है")

                has("alarm", "अलार्म") &&
                    has("laga", "lagao", "लगा", "लगाओ", "set", "सेट") ->
                    alarm(context, text, words)

                has("timer", "टाइमर") -> timer(context, text)

                has("battery", "बैटरी") -> battery(context)

                isCall(words) -> call(context, words)

                has("open", "ओपन", "kholo", "खोलो", "khol", "खोल", "launch") ->
                    openApp(context, text)

                else -> null
            }
        } catch (e: Exception) {
            "ये काम मैं नहीं कर पाई, Boss।"
        }
    }

    // ---------- समय पर lock ----------

    private val unlockWords = wordSet("unlock अनलॉक kholo खोलो")

    private fun scheduleLock(context: Context, command: String): String {
        val lower = command.lowercase()
        if (splitWords(clean(command)).any { it in unlockWords }) {
            return "समय वाला unlock अगले कदम में जुड़ेगा, Boss। अभी सिर्फ़ lock तय होता है"
        }
        val millis = if (lower.contains("बाद") || lower.contains("baad")) {
            NeviaClock.millisFromNow(lower)?.let { System.currentTimeMillis() + it }
        } else {
            NeviaClock.nextClockTime(
                lower.replace("बजकर", ":").replace("बजे", ":00").replace("मिनट", "")
            )
        } ?: return "समय समझ नहीं आया, Boss। जैसे: 10:21 पर लॉक करो, या 30 मिनट बाद लॉक करो"
        return NeviaScheduler.scheduleLock(context, millis, "फ़ोन लॉक होगा")
    }

    // ---------- समय, तारीख, वार, महीना, साल ----------

    private fun clockAnswer(text: String): String? {
        val w = splitWords(text)
        fun hit(vararg list: String) = list.any { clean(it) in w }
        // alarm और timer के "बजे" को समय का सवाल न समझो
        if (hit("alarm", "अलार्म", "timer", "टाइमर")) return null

        val time = hit("samay", "समय", "time", "baje", "बजे", "baja", "बजा", "ghadi", "घड़ी")
        val date = hit("tarikh", "तारीख", "date")
        val weekday = hit("var", "वार", "weekday", "din", "दिन")
        val month = hit("mahina", "महीना", "month")
        val year = hit("saal", "साल", "year", "varsh", "वर्ष")

        val asks = listOf(time, date, weekday, month, year).count { it }
        if (asks == 0) return null
        if (asks >= 2 || hit("sab", "सब", "full", "poori", "पूरी", "pura", "पूरा")) {
            return NeviaClock.fullText()
        }
        return when {
            time -> NeviaClock.timeText()
            date -> NeviaClock.dateText()
            weekday -> NeviaClock.weekdayText()
            month -> NeviaClock.monthText()
            else -> NeviaClock.yearText()
        }
    }

    // ---------- YouTube: search खोलो, नतीजों में गाना चुनो, फिर जाँचो ----------

    private fun youtubePlay(context: Context, command: String): String {
        var query = extractQuery(command, youtubeFillers)
        if (query.isEmpty()) query = "hindi film song"

        val url = "https://www.youtube.com/results?search_query=" + enc(query)
        val service = NeviaAccessibilityService.active
        if (service == null) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return "YouTube में $query खोल दिया। Accessibility चालू नहीं है, इसलिए गाना आप चुन लीजिए, Boss"
        }
        val open = service.openUrl(url)
        if (!open.ok) return "YouTube नहीं खुला, Boss"

        val words = query.split(" ").filter { it.length >= 2 }.ifEmpty { listOf(query) }
        pickVideo(service, query, words, 1)
        return "YouTube में $query खोल रही हूँ, Boss"
    }

    private fun pickVideo(
        service: NeviaAccessibilityService,
        query: String,
        words: List<String>,
        attempt: Int
    ) {
        val screen = service.snapshot()
        val card = screen?.nodes?.firstOrNull { isVideoCard(it, words) }
        if (card == null) {
            if (attempt < 6) {
                service.pause(700) { pickVideo(service, query, words, attempt + 1) }
            } else {
                NeviaLive.announce(
                    "YouTube में $query के नतीजे खुले हैं, Boss, पर सही गाना साफ़ नहीं दिखा। आप चुन लीजिए"
                )
            }
            return
        }
        service.click(card) { _ ->
            service.pause(1500) {
                val after = service.snapshot()
                val playing = after?.nodes?.any { isPlayerControl(it) } == true
                NeviaLive.announce(
                    if (playing) "$query चल रहा है, Boss"
                    else "गाना खोला है, पर चलने की पक्की जाँच नहीं हो पाई, Boss। एक बार देख लीजिए"
                )
            }
        }
    }

    private val blockedCardWords = setOf(
        "sponsored", "install", "ad", "ads", "shorts", "menu", "back", "search", "history",
        "subscribe", "playlist", "filter", "chapters", "home", "library", "notifications"
    )

    private fun isVideoCard(node: NeviaNode, words: List<String>): Boolean {
        if (node.role == "input" || node.role == "list") return false
        val label = node.label.lowercase()
        if (label.length < 8) return false
        val tokens = label.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()
        if (blockedCardWords.any { it in tokens }) return false
        if (!words.all { w -> label.contains(w) }) return false
        val looksLikeVideo = label.contains(" ago") || label.contains("views") ||
            label.contains("view") || label.contains("m ") || label.contains("k ") ||
            label.contains(" | ") || label.contains("million") || label.contains("hindi")
        return looksLikeVideo || label.length > 25
    }

    private fun isPlayerControl(node: NeviaNode): Boolean {
        val label = node.label.lowercase()
        return label.contains("pause") || label.contains("full screen") ||
            label.contains("fullscreen") || label.contains("miniplayer") ||
            label.contains("minimize") || label.contains("पॉज़") || label.contains("पॉज")
    }

    // ---------- Maps: जगह के लिए navigation खोलो ----------

    private fun mapsNavigate(context: Context, command: String): String {
        val place = extractQuery(command, mapsFillers)
        if (place.isEmpty()) {
            val launch = context.packageManager.getLaunchIntentForPackage(MAPS_PACKAGE)
            return if (launch != null) {
                context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Google Maps खोल दिया, Boss। जगह बताइए"
            } else {
                "कहाँ की लोकेशन लगाऊँ, Boss?"
            }
        }

        val hasMaps = try {
            context.packageManager.getPackageInfo(MAPS_PACKAGE, 0)
            true
        } catch (e: Exception) {
            false
        }

        val intent = if (hasMaps) {
            Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(place)))
                .setPackage(MAPS_PACKAGE)
        } else {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(place))
            )
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            val service = NeviaAccessibilityService.active
            if (service != null) {
                service.pause(3500) { tapMapsStart(service, place) }
            }
            "$place के लिए Maps खोल रही हूँ, Boss"
        } catch (e: ActivityNotFoundException) {
            "इस फ़ोन में Maps या browser नहीं मिला, Boss"
        }
    }

    private fun tapMapsStart(service: NeviaAccessibilityService, place: String) {
        val screen = service.snapshot()
        val start = screen?.nodes?.firstOrNull {
            it.role == "button" && (
                it.label.equals("Start", true) || it.label.contains("Start", true) ||
                    it.label.contains("शुरू")
                )
        }
        if (start == null) {
            NeviaLive.announce("$place की जगह Maps में खुल गई है, Boss। अगर navigation शुरू नहीं हुआ तो Start आप दबाइए")
            return
        }
        service.click(start) { result ->
            NeviaLive.announce(
                if (result.ok) "$place का navigation शुरू हो गया, Boss"
                else "$place की जगह खुली है, पर Start अपने-आप नहीं दब पाया। आप दबाइए, Boss"
            )
        }
    }

    // ---------- फ़ोन की जानकारी और usage ----------

    private fun deviceInfo(context: Context): String {
        return NeviaDeviceInfo.summary(context)
    }

    private fun appsInfo(context: Context): String {
        val list = NeviaDeviceInfo.apps(context)
        if (list.isEmpty()) return "कोई installed ऐप नहीं मिला, Boss। Permission जाँचिए"
        val names = list.take(10).joinToString(", ")
        return "आपके फ़ोन में ${list.size} ऐप्स installed हैं, Boss। कुछ नाम: $names"
    }

    private fun mostUsedApp(context: Context, week: Boolean): String {
        if (!NeviaUsage.hasAccess(context)) {
            context.startActivity(NeviaUsage.settingsIntent())
            return "Usage access चालू नहीं है। Settings खोल दी है, NEVIA AI को चालू कीजिए, Boss"
        }
        return if (week) NeviaUsage.weekTop(context) else NeviaUsage.todayTop(context)
    }

    private fun openUsageSettings(context: Context): String {
        context.startActivity(NeviaUsage.settingsIntent())
        return "Usage access की Settings खोल रही हूँ, Boss"
    }

    // ---------- helpers ----------

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private fun extractQuery(command: String, fillers: List<String>): String {
        val drop = fillers.map { clean(it) }.toSet()
        return splitWords(clean(command))
            .filter { it !in drop }
            .joinToString(" ")
            .trim()
    }

    private val youtubeFillers = listOf(
        "youtube", "यूट्यूब", "par", "पर", "pe", "पे", "chalao", "चलाओ", "play", "bajao",
        "बजाओ", "chala", "चला", "nevia", "नेविया", "ek", "एक", "ka", "का", "ki", "की",
        "ko", "को", "wala", "वाला", "wali", "वाली", "gaana", "gana", "गाना", "koi", "कोई",
        "kisi", "किसी", "song", "गाने", "mujhe", "मुझे", "do", "दो", "dikhao", "दिखाओ"
    )

    private val mapsFillers = listOf(
        "maps", "मैप", "map", "मैप्स", "google", "गूगल", "navigation", "लोकेशन", "lokeshan",
        "location", "रास्ता", "raasta", "direction", "डायरेक्शन", "lagao", "लगाओ", "lagado",
        "लगादो", "set", "सेट", "kholo", "खोलो", "dikhao", "दिखाओ", "ki", "की", "ka", "का",
        "ko", "को", "nevia", "नेविया", "mujhe", "मुझे", "pe", "पे", "par", "पर", "se", "से",
        "wahan", "वहाँ", "wahaan", "vahan", "chalao", "चलाओ", "start", "shuru", "शुरू"
    )

    private fun clean(value: String) =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD).replace("\u093C", "")

    private fun splitWords(value: String) =
        value.split(Regex("[\\s,.!?।:]+")).filter { it.isNotEmpty() }

    private fun wordSet(list: String) = list.split(" ").map { clean(it) }.toSet()

    private val questionWords = wordSet("kaise कैसे how kyon kyun kyu क्यों क्यूँ क्यूं why")

    private val callWords = wordSet("call कॉल dial डायल")
    private val phoneWords = wordSet("phone फोन")
    private val callVerbs = wordSet(
        "lagao लगाओ laga लगा lagado लगादो karo करो kar कर milao मिलाओ mila मिला"
    )
    private val fillerWords = callWords + phoneWords + callVerbs + wordSet(
        "ko को do दो de दे dijiye दीजिए please प्लीज़ to ka का ki की ke के par पर pe पे " +
            "nevia नेविया mujhe मुझे my meri मेरी mere मेरे number नंबर zara ज़रा ek एक " +
            "hey na ना ji जी"
    )

    private val messageWords = wordSet("message msg sms मैसेज मेसेज संदेश")
    private val whatsappWords = wordSet("whatsapp व्हाट्सएप व्हाट्सऐप वॉट्सऐप वाट्सएप")
    private val sendVerbs = wordSet(
        "bhejo भेजो bhej भेज bhejna भेजना bhejdo भेजदो send karo करो kar कर likho लिखो"
    )
    private val bodyMarkers = wordSet("कि ki that saying")
    private val notMessage = callWords + wordSet(
        "open ओपन kholo खोलो khol खोल band बंद padho पढ़ो padh पढ़ read sunao सुनाओ " +
            "delete मिटाओ dikhao दिखाओ"
    )

    private fun message(context: Context, command: String): String? {
        val tokens = command.trim().split(Regex("\\s+"))

        var cut = -1
        var triggered = false
        for ((i, token) in tokens.withIndex()) {
            val word = clean(token).trim(',', '.', '!', '?', '।', ':')
            if (triggered && word in bodyMarkers) {
                cut = i
                break
            }
            if (word in messageWords || word in whatsappWords || word in sendVerbs) {
                triggered = true
            }
            if (triggered && token.endsWith(":")) {
                cut = i + 1
                break
            }
        }

        val marker = cut >= 0 && cut < tokens.size &&
            clean(tokens[cut]).trim(',', '.') in bodyMarkers
        val headTokens = if (cut >= 0) tokens.take(cut) else tokens
        val body = if (cut >= 0) {
            tokens.drop(if (marker) cut + 1 else cut).joinToString(" ").trim()
        } else ""

        val head = splitWords(clean(headTokens.joinToString(" ")))
        val whatsapp = head.any { it in whatsappWords }
        val isMessage = head.any { it in messageWords || it in whatsappWords } &&
            (body.isNotEmpty() || head.any { it in sendVerbs } ||
                head.firstOrNull() in messageWords) &&
            head.none { it in notMessage || it in questionWords }
        if (!isMessage) return null

        var number = spokenNumber(head)
        var name = number
        if (number.length < 5) {
            val extra = fillerWords + messageWords + whatsappWords + sendVerbs +
                wordSet("a an on send text वाला")
            val query = head.filter { it !in extra }
            if (query.isEmpty()) return "किसे message भेजूँ, Boss?"
            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return "Contacts की permission चालू कीजिए, Boss"
            }
            val found = findContacts(context, query)
            if (found.isEmpty()) return "इस नाम का contact नहीं मिला, Boss"
            if (found.size > 1) {
                return "कई contacts मिले: " +
                    found.take(4).joinToString(", ") { it.first } +
                    "। पूरा नाम बताइए"
            }
            name = found[0].first
            number = found[0].second
        }

        if (body.isEmpty()) {
            return "क्या लिखूँ, Boss? ऐसे बोलिए: $name को message भेजो कि मैं आ रहा हूँ"
        }
        return if (whatsapp) openWhatsApp(context, number, name, body)
        else openSms(context, number, name, body)
    }

    private fun openSms(context: Context, number: String, name: String, body: String): String {
        context.startActivity(
            Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
                .putExtra("sms_body", body)
        )
        return "$name के लिए SMS तैयार है, Send आप दबाइए"
    }

    private fun openWhatsApp(context: Context, number: String, name: String, body: String): String {
        var digits = number.filter { it.isDigit() }
        if (!number.trim().startsWith("+")) {
            digits = digits.trimStart('0')
            if (digits.length == 10) digits = "91$digits"
        }
        val link = Uri.parse("https://wa.me/$digits?text=" + Uri.encode(body))
        for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, link).setPackage(app))
                return "$name के लिए WhatsApp message तैयार है, Send आप दबाइए"
            } catch (e: ActivityNotFoundException) {
                continue
            }
        }
        return "इस फ़ोन में WhatsApp नहीं मिला"
    }

    private fun isCall(words: List<String>): Boolean {
        if (words.any { it in wordSet("open ओपन kholo खोलो khol खोल band बंद silent साइलेंट") }) {
            return false
        }
        val first = words.firstOrNull { it != "nevia" && it != clean("नेविया") }
        val verb = words.any { it in callVerbs }
        return (words.any { it in callWords } && (verb || first in callWords)) ||
            (words.any { it in phoneWords } && verb)
    }

    private val numberWords: Map<String, String> = listOf(
        "zero shunya शून्य जीरो ज़ीरो",
        "one ek एक वन",
        "two do दो टू",
        "three teen तीन थ्री",
        "four char chaar चार फोर",
        "five paanch panch पांच पाँच फाइव",
        "six chhe chhah che छह छे छः सिक्स",
        "seven saat सात सेवन",
        "eight aath आठ एट",
        "nine nau नौ नाइन"
    ).flatMapIndexed { digit, line ->
        line.split(" ").map { clean(it) to digit.toString() }
    }.toMap()

    private fun spokenNumber(words: List<String>): String {
        val number = StringBuilder()
        var times = 1
        words.forEachIndexed { i, word ->
            val isDo = (word == "do" || word == clean("दो")) &&
                i > 0 && (words[i - 1] in callVerbs || words[i - 1] in sendVerbs)
            val digits = word.mapNotNull {
                val d = Character.digit(it, 10)
                when {
                    d >= 0 -> d.toString()
                    it == '+' -> "+"
                    else -> null
                }
            }.joinToString("")
            val value = if (digits.isNotEmpty()) digits else if (isDo) null else numberWords[word]
            when {
                word == "double" || word == clean("डबल") -> times = 2
                word == "triple" || word == clean("ट्रिपल") -> times = 3
                value != null -> {
                    repeat(times) { number.append(value) }
                    times = 1
                }
            }
        }
        return number.toString()
    }

    private fun call(context: Context, words: List<String>): String? {
        val number = spokenNumber(words)
        if (number.length >= 3) return openDialer(context, number, number)

        val query = words.filter { it !in fillerWords }
        if (query.isEmpty()) return "किसे call लगाऊँ, Boss? नाम या number बताइए"

        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return "Contacts की permission चालू कीजिए, Boss"
        }

        val found = findContacts(context, query)
        return when {
            found.isEmpty() -> "इस नाम का contact नहीं मिला, Boss"
            found.size == 1 -> openDialer(context, found[0].second, found[0].first)
            else -> "कई contacts मिले: " +
                found.take(4).joinToString(", ") { it.first } +
                "। पूरा नाम बताइए"
        }
    }

    private fun openDialer(context: Context, number: String, name: String): String {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        return "$name dialer में खोल दिया, call button आप दबाइए"
    }

    private fun findContacts(context: Context, query: List<String>): List<Pair<String, String>> {
        val phone = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val columns = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val all = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(
            phone, columns, null, null,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY + " DESC"
        )?.use {
            while (it.moveToNext()) {
                val name = it.getString(0) ?: continue
                val num = it.getString(1) ?: continue
                all.add(name to num)
            }
        }
        val contacts = all.distinctBy { it.first.lowercase() }

        val wanted = query.map { alias(it) }
        val exact = contacts.filter { c -> nameWords(c.first).map { alias(it) } == wanted }
        if (exact.isNotEmpty()) return exact

        val part = contacts.filter { c ->
            val names = nameWords(c.first).map { alias(it) }
            wanted.all { it in names }
        }
        if (part.isNotEmpty()) return part

        val keys = wanted.map { soundKey(it) }
        return contacts.filter { c ->
            val names = nameWords(c.first).map { soundKey(it) }
            keys.all { it.isNotEmpty() && it in names }
        }
    }

    private fun nameWords(name: String) =
        clean(name).split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

    private val aliases: Map<String, String> = listOf(
        "मम्मी" to "mummy", "पापा" to "papa", "भैया" to "bhaiya", "भाई" to "bhai",
        "दीदी" to "didi", "मामा" to "mama", "चाचा" to "chacha", "मॉम" to "mom",
        "डैड" to "dad", "सर" to "sir"
    ).associate { clean(it.first) to it.second }

    private fun alias(word: String) = aliases[word] ?: word

    private val consonants: Map<Char, String> = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh",
        'ष' to "sh", 'स' to "s", 'ह' to "h", 'ळ' to "l"
    )
    private val vowels: Map<Char, String> = mapOf(
        'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u",
        'ऋ' to "ri", 'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o",
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u", 'ृ' to "ri",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o",
        'ं' to "n", 'ँ' to "n"
    )

    private fun toLatin(word: String): String {
        val out = StringBuilder()
        word.forEachIndexed { i, c ->
            val consonant = consonants[c]
            when {
                consonant != null -> {
                    out.append(consonant)
                    val next = word.getOrNull(i + 1)
                    if (next == null || next !in "ािीुूृेैोौॉ्") out.append('a')
                }
                c in vowels -> out.append(vowels[c])
                c != '्' -> out.append(c)
            }
        }
        return out.toString()
    }

    private fun soundKey(word: String): String {
        var s = toLatin(word)
            .replace("ph", "f").replace("sh", "s").replace("th", "t").replace("dh", "d")
            .replace("ck", "k").replace("w", "v").replace("z", "j").replace("q", "k")
            .replace("nb", "mb").replace("np", "mp")
        if (s.length > 1 && s.endsWith("y")) s = s.dropLast(1) + "i"
        if (s.isEmpty()) return ""
        val first = if (s[0] in "aeiou") 'a' else s[0]
        val key = first + s.drop(1).filter { it !in "aeiou" }
        return key.replace(Regex("(.)\\1+"), "$1")
    }

    private fun torch(context: Context, on: Boolean): String {
        val camera = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = camera.cameraIdList.firstOrNull {
            camera.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "इस फ़ोन में torch नहीं मिली"
        camera.setTorchMode(id, on)
        return if (on) "Torch जला दी, Boss" else "Torch बंद कर दी, Boss"
    }

    private fun volume(context: Context, direction: Int, answer: String): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return answer
    }

    private fun media(context: Context, code: Int, answer: String): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return answer
    }

    private fun alarm(context: Context, text: String, words: List<String>): String {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?").find(text)
            ?: return "कितने बजे का alarm लगाऊँ?"
        var hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (hour > 23 || minute > 59) return "ये समय समझ नहीं आया"

        fun has(vararg list: String) = list.any { clean(it) in words }
        val morning = has("subah", "सुबह", "am")
        val noon = has("dopahar", "दोपहर")
        val evening = has("shaam", "sham", "शाम", "pm")
        val night = has("raat", "रात")

        if (hour in 1..12 && !(morning || noon || evening || night)) {
            return "सुबह या शाम? ऐसे बोलिए: सुबह $hour बजे का alarm लगाओ"
        }
        if ((evening || noon) && hour < 12) hour += 12
        if (night && hour in 6..11) hour += 12
        if ((morning || night) && hour == 12) hour = 0

        context.startActivity(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
        )
        return "Clock app में alarm का समय भेज दिया, एक बार देख लीजिए"
    }

    private fun timer(context: Context, text: String): String? {
        val number = Regex("\\d+").find(text)?.value?.toIntOrNull() ?: return null
        val seconds = when {
            text.contains("second") || text.contains(clean("सेकंड")) -> number
            text.contains("hour") || text.contains(clean("घंटे")) ||
                text.contains(clean("घंटा")) || text.contains("ghant") -> number * 3600
            else -> number * 60
        }
        if (seconds !in 1..86400) return "Timer 24 घंटे तक का ही लग सकता है"
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
        )
        return "Clock app में timer भेज दिया, एक बार देख लीजिए"
    }

    private fun battery(context: Context): String {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return "Battery $level प्रतिशत है, Boss"
    }

    private fun openApp(context: Context, text: String): String? {
        fun said(vararg list: String) = list.any { text.contains(clean(it)) }

        if (said("settings", "setting", "सेटिंग")) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
            return "Settings खोल रही हूँ"
        }
        if (said("camera", "कैमरा")) {
            context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            return "Camera खोल रही हूँ"
        }

        val spoken = when {
            said("यूट्यूब") -> "youtube"
            said("व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप", "वाट्सएप") -> "whatsapp"
            said("इंस्टाग्राम") -> "instagram"
            said("फेसबुक") -> "facebook"
            said("क्रोम") -> "chrome"
            said("मैप") -> "maps"
            else -> text
        }

        val manager = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = manager.queryIntentActivities(launcher, 0)
            .map { it to clean(it.loadLabel(manager).toString()) }
            .filter { it.second.length >= 2 && spoken.contains(it.second) }
            .maxByOrNull { it.second.length }
            ?: return null

        val start = manager.getLaunchIntentForPackage(app.first.activityInfo.packageName)
            ?: return null
        if (app.first.activityInfo.packageName != context.packageName) {
            NeviaOverlayService.start(context)
        }
        context.startActivity(start)
        return "${app.first.loadLabel(manager)} खोल रही हूँ"
    }
}
