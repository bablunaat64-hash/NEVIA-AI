package com.rupnath.nevia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

// तय समय पर फ़ोन लॉक करना
object NeviaScheduler {

    private const val ACTION_LOCK = "com.rupnath.nevia.SCHEDULE_LOCK"
    private const val EXTRA_KIND = "kind"

    const val AFTER_LOCK_LINE = "बॉस, आपके आदेश से फ़ोन लॉक कर दिया गया है।"

    private const val FAIL_LINE =
        "बॉस, समय पर फ़ोन लॉक नहीं हो पाया। Accessibility चालू कीजिए।"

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

    class ScheduleReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_LOCK) return
            val app = context.applicationContext

            // बोलने तक फ़ोन का processor जागा रहे
            val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nevia:lockvoice")
                .acquire(15_000L)

            val locked = NeviaAccessibilityService.active?.lockScreen() == true
            if (locked) NeviaCode.markTimed(app)
            val line = if (locked) AFTER_LOCK_LINE else FAIL_LINE
            NeviaLive.announce(line)
            Handler(Looper.getMainLooper()).postDelayed({
                NeviaCode.play(app, if (locked) "lock_line" else "lock_failed", line)
            }, 1200)
        }
    }
}
