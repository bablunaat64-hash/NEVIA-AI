package com.rupnath.nevia

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo

// Voice Unlock: PIN, Password या Pattern सिर्फ़ फ़ोन में encrypted रहता है, कहीं भेजा नहीं जाता
object NeviaUnlock {
    const val PIN = "pin"
    const val PASSWORD = "password"
    const val PATTERN = "pattern" // dots 1 से 9, जैसे "14789"

    private const val PREFS = "nevia_unlock"
    private const val SECRET = "unlock_secret"
    private const val UI = "com.android.systemui:id/"

    private val main = Handler(Looper.getMainLooper())
    private var busy = false

    fun save(context: Context, type: String, secret: String) {
        NeviaKey.save(context, secret, SECRET)
        // नई जानकारी टेस्ट पास होने तक Off रहेगी
        prefs(context).edit().putString("type", type).putBoolean("on", false).apply()
    }

    fun type(context: Context): String = prefs(context).getString("type", PIN) ?: PIN

    fun hasSecret(context: Context): Boolean = !NeviaKey.load(context, SECRET).isNullOrEmpty()

    fun isOn(context: Context): Boolean = prefs(context).getBoolean("on", false)

    fun setOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("on", on).apply()
    }

    // आवाज़ वाला "लॉक करो"
    fun lock(context: Context): NeviaResult {
        if (!isOn(context)) return NeviaResult(false, "Voice Unlock बंद है")
        val service = NeviaAccessibilityService.active
            ?: return NeviaResult(false, "Accessibility बंद है")
        return if (lockNow(service)) NeviaResult(true, "फ़ोन लॉक कर दिया")
        else NeviaResult(false, "इस फ़ोन पर लॉक नहीं हो पाया")
    }

    // आवाज़ वाला "अनलॉक करो"
    fun unlock(context: Context, onDone: (NeviaResult) -> Unit) {
        if (!isOn(context)) return onDone(NeviaResult(false, "Voice Unlock बंद है"))
        run(context, false, onDone)
    }

    // Save के बाद वाला टेस्ट: लॉक करके खुद खोलना
    fun test(context: Context, onDone: (NeviaResult) -> Unit) {
        run(context, true, onDone)
    }

    private fun run(context: Context, lockFirst: Boolean, onDone: (NeviaResult) -> Unit) {
        val service = NeviaAccessibilityService.active
            ?: return onDone(NeviaResult(false, "Accessibility बंद है"))
        val secret = NeviaKey.load(context, SECRET)
        if (secret.isNullOrEmpty()) {
            return onDone(NeviaResult(false, "पहले PIN, Password या Pattern save करें"))
        }
        if (busy) return onDone(NeviaResult(false, "पिछली कोशिश अभी चल रही है"))
        busy = true

        // screen बंद होने पर भी काम रुके नहीं
        val power = service.getSystemService(Context.POWER_SERVICE) as PowerManager
        val awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nevia:unlock")
        awake.acquire(30_000)

        fun finish(result: NeviaResult) {
            busy = false
            if (lockFirst) setOn(context, result.ok)
            if (awake.isHeld) awake.release()
            onDone(result)
        }

        if (lockFirst) {
            if (!lockNow(service)) {
                return finish(NeviaResult(false, "इस फ़ोन पर लॉक नहीं हो पाया"))
            }
            main.postDelayed({
                wake(service)
                main.postDelayed({
                    if (!locked(service)) {
                        finish(NeviaResult(false, "Lock तुरंत नहीं लगा, इसलिए टेस्ट नहीं हुआ"))
                    } else {
                        attempt(service, secret, 1, ::finish)
                    }
                }, 1200)
            }, 2500)
        } else {
            wake(service)
            main.postDelayed({
                if (!locked(service)) finish(NeviaResult(true, "फ़ोन पहले से खुला है"))
                else attempt(service, secret, 1, ::finish)
            }, 1200)
        }
    }

    // ज़्यादा से ज़्यादा 2 कोशिश
    private fun attempt(
        service: NeviaAccessibilityService, secret: String, number: Int,
        finish: (NeviaResult) -> Unit
    ) {
        wake(service)
        swipeUp(service)
        main.postDelayed({
            val entered = locked(service) && enter(service, secret)
            main.postDelayed({
                when {
                    !locked(service) -> finish(NeviaResult(true, "फ़ोन अनलॉक हो गया"))
                    number < 2 -> attempt(service, secret, number + 1, finish)
                    else -> {
                        // गलत जानकारी बार बार न डले, इसलिए Off
                        if (entered) setOn(service, false)
                        finish(NeviaResult(false, "अनलॉक नहीं हो पाया"))
                    }
                }
            }, 4000)
        }, 1500)
    }

    private fun lockNow(service: AccessibilityService): Boolean =
        Build.VERSION.SDK_INT >= 28 &&
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)

    private fun locked(context: Context): Boolean =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked

    @Suppress("DEPRECATION")
    private fun wake(context: Context) {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "nevia:screen"
        ).acquire(8_000)
    }

    private fun swipeUp(service: AccessibilityService) {
        val screen = service.resources.displayMetrics
        val x = screen.widthPixels / 2f
        val path = Path()
        path.moveTo(x, screen.heightPixels * 0.85f)
        path.lineTo(x, screen.heightPixels * 0.2f)
        draw(service, path, 300)
    }

    private fun draw(service: AccessibilityService, path: Path, millis: Long): Boolean {
        val stroke = GestureDescription.StrokeDescription(path, 0, millis)
        return service.dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(), null, null
        )
    }

    // lock screen पर जानकारी डालना; false का मतलब कुछ नहीं डला
    private fun enter(service: AccessibilityService, secret: String): Boolean {
        return try {
            val root = service.rootInActiveWindow ?: return false
            when (type(service)) {
                PATTERN -> pattern(service, root, secret)
                PASSWORD -> password(root, secret)
                else -> pin(service, root, secret)
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun pin(
        service: AccessibilityService, root: AccessibilityNodeInfo, secret: String
    ): Boolean {
        // पहले सारे बटन मिल जाएँ, तभी दबाना शुरू करें
        val keys = secret.map { digit ->
            byId(root, "key$digit") ?: find(root) { label(it) == digit.toString() }
                ?: return false
        }
        keys.forEachIndexed { index, key ->
            main.postDelayed({ click(service, key) }, index * 150L)
        }
        main.postDelayed({
            val ok = byId(root, "key_enter") ?: find(root) {
                val name = label(it).lowercase()
                name == "enter" || name == "ok"
            }
            // कुछ फ़ोन आख़िरी अंक पर खुद खुल जाते हैं
            if (ok != null && locked(service)) click(service, ok)
        }, keys.size * 150L + 200)
        return true
    }

    private fun password(root: AccessibilityNodeInfo, secret: String): Boolean {
        val box = find(root) { it.isEditable } ?: return false
        val value = Bundle()
        value.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, secret)
        if (!box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, value)) return false
        if (Build.VERSION.SDK_INT >= 30) {
            box.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } else {
            byId(root, "key_enter")?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        return true
    }

    private fun pattern(
        service: AccessibilityService, root: AccessibilityNodeInfo, secret: String
    ): Boolean {
        val grid = byId(root, "lockPatternView")
            ?: find(root) { it.viewIdResourceName?.contains("pattern", true) == true && it.childCount == 0 }
            ?: return false
        val area = Rect()
        grid.getBoundsInScreen(area)
        val side = minOf(area.width(), area.height()).toFloat()
        val left = area.exactCenterX() - side / 2
        val top = area.exactCenterY() - side / 2
        val path = Path()
        secret.forEachIndexed { index, dot ->
            val place = dot - '1'
            if (place !in 0..8) return false
            val x = left + side * (place % 3 * 2 + 1) / 6
            val y = top + side * (place / 3 * 2 + 1) / 6
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        return draw(service, path, secret.length * 120L)
    }

    private fun click(service: AccessibilityService, node: AccessibilityNodeInfo) {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
        val area = Rect()
        node.getBoundsInScreen(area)
        val path = Path()
        path.moveTo(area.exactCenterX(), area.exactCenterY())
        draw(service, path, 50)
    }

    private fun label(node: AccessibilityNodeInfo): String =
        (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()

    private fun byId(root: AccessibilityNodeInfo, id: String): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByViewId(UI + id).firstOrNull()

    private fun find(
        node: AccessibilityNodeInfo, depth: Int = 0,
        match: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (match(node)) return node
        if (depth > 30) return null
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            find(child, depth + 1, match)?.let { return it }
        }
        return null
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
