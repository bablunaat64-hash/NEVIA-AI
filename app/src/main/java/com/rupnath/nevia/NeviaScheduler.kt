package com.rupnath.nevia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

// तय समय पर फ़ोन लॉक या अनलॉक करना (AlarmManager से, NEVIA बंद हो तब भी)
object NeviaScheduler {

    private const val ACTION_LOCK = "com.rupnath.nevia.SCHEDULE_LOCK"
    private const val ACTION_UNLOCK = "com.rupnath.nevia.SCHEDULE_UNLOCK"
    private const val EXTRA_KIND = "kind"

    // समय वाला lock तय करो; unlock बाद में पूछा जाएगा
    fun scheduleLock(context: Context, atMillis: Long, label: String): String {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleReceiver::class.java)
            .setAction(ACTION_LOCK)
            .putExtra(EXTRA_KIND, "lock")
        val pending = PendingIntent.getBroadcast(
            context, 4101, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
            alarm.set(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } else {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
        return "ठीक ${NeviaClock.clockLabel(atMillis)} पर $label, Boss। समय तय कर दिया है"
    }

    // लॉक होने के बाद NEVIA को बोलने के लिए वाक्य
    const val AFTER_LOCK_LINE =
        "बॉस, आपके आदेश से फ़ोन लॉक कर दिया गया है। अनलॉक करने के लिए सीक्रेट कोड बताइए।"

    // ज़रूरी: लॉक के बाद NEVIA को बोलने के लिए Live का text भेजो
    class ScheduleReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_LOCK) return
            // फ़ोन को lock करने का काम, यह नेविया की Accessibility से होता है
            val service = NeviaAccessibilityService.active
            val locked = service?.lockScreen() == true
            if (locked) NeviaLive.announce(AFTER_LOCK_LINE)
            else NeviaLive.announce("समय पर फ़ोन लॉक नहीं हो पाया, Boss। Accessibility चालू कीजिए।")
        }
    }
}
