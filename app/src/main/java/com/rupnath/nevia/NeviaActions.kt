package com.rupnath.nevia

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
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

                has("call", "कॉल", "dial", "डायल") -> dial(context, text)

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

    private fun dial(context: Context, text: String): String? {
        val number = text.filter { it.isDigit() || it == '+' }
        if (number.length < 3) return null
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        return "Number dialer में खोल दिया, call button आप दबाइए"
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
