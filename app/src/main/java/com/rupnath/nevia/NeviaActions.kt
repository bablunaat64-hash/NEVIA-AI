package com.rupnath.nevia

import android.Manifest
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
import java.text.Normalizer

object NeviaActions {

    /** Phone command ho to jawab lautata hai, warna null (tab Gemini jawab dega). */
    fun run(context: Context, command: String): String? {
        val text = clean(command)
        val words = text.split(Regex("[\\s,.!?।]+")).filter { it.isNotEmpty() }
        fun has(vararg list: String) = list.any { clean(it) in words }

        // "कैसे" और "क्यों" वाले सवाल command नहीं हैं
        if (has("kaise", "कैसे", "how", "kyon", "kyun", "kyu", "क्यों", "क्यूँ", "क्यूं", "why")) {
            return null
        }
        // battery की सलाह माँगी हो तो Gemini जवाब देगा
        if (has("battery", "बैटरी") &&
            has("bachaye", "bachane", "बचाएँ", "बचाएं", "बचाने", "tips", "tarike", "तरीके",
                "jaldi", "जल्दी", "save", "drain")
        ) {
            return null
        }

        return try {
            val off = has("off", "band", "बंद", "ऑफ", "bujhao", "बुझाओ", "bujha", "बुझा")
            val on = has("on", "ऑन", "chalu", "चालू", "jalao", "जलाओ", "jala", "जला")

            when {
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

    private fun clean(value: String) =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD).replace("\u093C", "")

    private fun wordSet(list: String) = list.split(" ").map { clean(it) }.toSet()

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
            // "लगा दो" वाला "दो" number नहीं है
            val isDo = (word == "do" || word == clean("दो")) &&
                i > 0 && words[i - 1] in callVerbs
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

        // आवाज़ से मिलता-जुलता नाम (हिंदी और English दोनों)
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
                    // मात्रा या हलंत न हो तो "a" जुड़ता है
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
        context.startActivity(start)
        return "${app.first.loadLabel(manager)} खोल रही हूँ"
    }
}
