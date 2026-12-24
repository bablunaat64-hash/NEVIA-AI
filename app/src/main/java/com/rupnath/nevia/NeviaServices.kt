package com.rupnath.nevia

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent

// अभी खाली: feature बनने पर इसमें काम जुड़ेगा
class NeviaAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}

data class NeviaNote(val app: String, val title: String, val text: String, val time: Long)

// notifications सिर्फ़ माँगने पर पढ़ी जाती हैं, save नहीं होतीं
class NeviaNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        active = this
    }

    override fun onListenerDisconnected() {
        active = null
    }

    override fun onDestroy() {
        active = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var active: NeviaNotificationService? = null

        /** null का मतलब: Notification Access चालू या जुड़ा नहीं है */
        fun read(context: Context): List<NeviaNote>? {
            val service = active ?: return null
            return try {
                service.activeNotifications
                    .filter { show(context, it) }
                    .mapNotNull { note(context, it) }
                    .sortedByDescending { it.time }
            } catch (e: Exception) {
                null
            }
        }

        // गाना, download जैसी चलती notifications और group का सार छोड़ देते हैं
        private fun show(context: Context, item: StatusBarNotification): Boolean =
            item.packageName != context.packageName &&
                !item.isOngoing &&
                item.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0

        private fun note(context: Context, item: StatusBarNotification): NeviaNote? {
            val extras = item.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
            if (title.isBlank() && text.isBlank()) return null
            val manager = context.packageManager
            val app = try {
                manager.getApplicationLabel(
                    manager.getApplicationInfo(item.packageName, 0)
                ).toString()
            } catch (e: Exception) {
                item.packageName
            }
            return NeviaNote(app, title, text, item.postTime)
        }
    }
}
