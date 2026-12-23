package com.rupnath.nevia

import android.accessibilityservice.AccessibilityService
import android.service.notification.NotificationListenerService
import android.view.accessibility.AccessibilityEvent

// अभी खाली: feature बनने पर इसमें काम जुड़ेगा
class NeviaAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}

// अभी खाली: कोई notification पढ़ी या save नहीं होती
class NeviaNotificationService : NotificationListenerService()
