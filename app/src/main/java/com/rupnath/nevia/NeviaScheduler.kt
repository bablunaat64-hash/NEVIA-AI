package com.rupnath.nevia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import java.util.Locale

// तय समय पर फ़ोन लॉक करना और लॉक के बाद बोलना
object NeviaScheduler {

    private const val ACTION_LOCK = "com.rupnath.nevia.SCHEDULE_LOCK"
    private const val EXTRA_KIND = "kind"

    // लॉक होने के बाद NEVIA का वाक्य
    const val AFTER_LOCK_LINE =
        "बॉस, आपके आदेश से फ़ोन लॉक कर दिया गया है। अनलॉक करने के लिए सीक्रेट कोड बताइए।"

    private const val FAIL_LINE =
        "बॉस, समय पर फ़ोन लॉक नहीं हो पाया। Accessibility चालू कीजिए।"

    private var tts: TextToSpeech? = null
    private var player: MediaPlayer? = null

    fun scheduleLock(context: Context, atMillis: Long, label: String): String {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleReceiver::class.java)
            .setAction(ACTION_LOCK)
            .putExtra(EXTRA_KIND, "lock")
        val pending = PendingIntent.getBroadcast(
            context, 4101, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val time = NeviaClock.clockLabel(atMillis)
        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
            return "$time के आसपास $label, Boss। Alarms and reminders की अनुमति बंद है, " +
                "इसलिए समय आगे पीछे हो सकता है"
        }
        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        return "ठीक $time पर $label, Boss। समय तय कर दिया है"
    }

    // res/raw में audio हो तो वही चलेगा, वरना फ़ोन की आवाज़ बोलेगी
    private fun speak(context: Context, line: String, audioName: String) {
        val app = context.applicationContext
        val id = app.resources.getIdentifier(audioName, "raw", app.packageName)
        if (id != 0) {
            player?.release()
            player = MediaPlayer.create(app, id)
            player?.start()
            return
        }
        tts?.shutdown()
        tts = TextToSpeech(app) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "nevia_lock")
            }
        }
    }

    class ScheduleReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_LOCK) return
            val app = context.applicationContext

            // बोलने तक फ़ोन का processor जागा रहे
            val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nevia:lockvoice")
                .acquire(15_000L)

            val locked = NeviaAccessibilityService.active?.lockScreen() == true
            val line = if (locked) AFTER_LOCK_LINE else FAIL_LINE
            NeviaLive.announce(line)
            Handler(Looper.getMainLooper()).postDelayed({
                speak(app, line, if (locked) "lock_line" else "lock_failed")
            }, 1200)
        }
    }
}
