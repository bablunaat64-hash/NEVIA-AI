package com.rupnath.nevia

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.Notification
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

// screen की एक चीज़ (button, box, लिखा हुआ text)
class NeviaNode(
    val id: Int,
    val role: String,
    val label: String,
    val viewId: String,
    val anchor: String,
    val bounds: Rect,
    val password: Boolean,
    val info: AccessibilityNodeInfo
)

class NeviaSnapshot(val packageName: String, val nodes: List<NeviaNode>) {
    // screen बदली या नहीं, यह इससे पता चलता है
    val signature: Int =
        (packageName + nodes.joinToString("|") {
            "${it.role}:${it.viewId}:${it.label}:${it.bounds.top}"
        }).hashCode()
}

class NeviaResult(val ok: Boolean, val message: String, val needsConfirm: Boolean = false)

// सिर्फ़ OTP, bank और card के नंबर छिपाते हैं, बाकी text वैसा ही रहता है
object NeviaMask {
    private const val HIDDEN = "******"

    private val otpWords = Regex(
        "(?i)\\botp\\b|ओटीपी|verification\\s*code|one[- ]time|security\\s*code|वेरिफिकेशन"
    )
    private val otpNumber = Regex("\\p{Nd}(?:[ -]?\\p{Nd}){3,7}")
    private val bankNumber = Regex(
        "(?i)(\\ba/c|\\baccount\\b|\\bacct\\b|\\bcard\\b|\\bifsc\\b|खाता|कार्ड)" +
            "([^\\p{Nd}\\n]{0,25}?)([Xx*\\p{Nd}][Xx* \\-\\p{Nd}]{2,}\\p{Nd})"
    )
    private val ifsc = Regex("\\b[A-Z]{4}0[A-Z0-9]{6}\\b")
    private val cardNumber = Regex("\\b(?:\\p{Nd}{4}[ -]?){3}\\p{Nd}{4}\\b")
    private val year = Regex("(19|20)\\p{Nd}{2}")
    private val onlyNumber = Regex("[Xx* \\-\\p{Nd}]{4,}")

    fun isOtp(text: String) = otpWords.containsMatchIn(text)

    fun hide(text: String, anchor: String = "", otpScreen: Boolean = false): String {
        var out = text
        val number = onlyNumber.matches(out.trim()) && !year.matches(out.trim())
        // label एक जगह और नंबर दूसरी जगह हो
        if (number && (otpScreen || isOtp(anchor) ||
                bankNumber.containsMatchIn("$anchor ${out.trim()}"))
        ) {
            return HIDDEN
        }
        if (isOtp(out)) out = otpNumber.replace(out, HIDDEN)
        out = bankNumber.replace(out) {
            val value = it.groupValues[3]
            if (year.matches(value)) it.value else it.groupValues[1] + it.groupValues[2] + HIDDEN
        }
        out = ifsc.replace(out, HIDDEN)
        return cardNumber.replace(out, HIDDEN)
    }
}

// हाथ: screen देखना और उस पर काम करना
class NeviaAccessibilityService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val name = event.packageName?.toString() ?: return
        // keyboard और system की खिड़कियाँ नहीं गिनते
        if (name != packageName && packageManager.getLaunchIntentForPackage(name) != null) {
            lastActivePackage = name
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        active = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        active = null
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------- screen देखना ----------

    private class Raw(
        val info: AccessibilityNodeInfo,
        val role: String,
        val text: String,
        val anchor: String,
        val bounds: Rect,
        val useful: Boolean
    )

    fun snapshot(): NeviaSnapshot? {
        return try {
            val root = rootInActiveWindow ?: return null
            val screen = Rect(
                0, 0,
                resources.displayMetrics.widthPixels,
                resources.displayMetrics.heightPixels * 2
            )
            val found = mutableListOf<Raw>()
            var seen = 0
            var lastText = ""

            fun walk(node: AccessibilityNodeInfo, depth: Int) {
                if (depth > 40 || seen > 1500 || found.size >= 200) return
                seen++
                val bounds = Rect()
                node.getBoundsInScreen(bounds)
                val action = node.isClickable || node.isEditable || node.isScrollable
                var text = ownText(node)
                if (text.isEmpty() && node.isClickable) text = childText(node, 0).take(120)
                if (node.isVisibleToUser && !bounds.isEmpty && Rect.intersects(screen, bounds) &&
                    (action || text.isNotEmpty())
                ) {
                    val role = when {
                        node.isEditable -> "input"
                        node.isClickable -> "button"
                        node.isScrollable -> "list"
                        else -> "text"
                    }
                    found.add(Raw(node, role, text, lastText, bounds, action))
                }
                if (text.isNotEmpty() && !node.isPassword) lastText = text.take(80)
                for (i in 0 until node.childCount) {
                    walk(node.getChild(i) ?: continue, depth + 1)
                }
            }
            walk(root, 0)

            val otpScreen = found.any { NeviaMask.isOtp(it.text) }
            val chosen = (found.filter { it.useful } + found.filter { !it.useful })
                .take(MAX_NODES).toHashSet()
            val nodes = found.filter { it in chosen }.mapIndexed { index, raw ->
                val secret = raw.info.isPassword
                NeviaNode(
                    id = index + 1,
                    role = raw.role,
                    label = if (secret) "password box"
                    else NeviaMask.hide(raw.text, raw.anchor, otpScreen).take(160),
                    viewId = raw.info.viewIdResourceName.orEmpty(),
                    anchor = NeviaMask.hide(raw.anchor),
                    bounds = raw.bounds,
                    password = secret,
                    info = raw.info
                )
            }
            NeviaSnapshot(root.packageName?.toString().orEmpty(), nodes)
        } catch (e: Exception) {
            null
        }
    }

    private fun ownText(node: AccessibilityNodeInfo): String {
        if (node.isPassword) return ""
        val value = node.contentDescription?.takeIf { it.isNotBlank() }
            ?: node.text?.takeIf { it.isNotBlank() }
            ?: node.hintText
        return value?.toString()?.trim().orEmpty()
    }

    // button पर अपना नाम न हो तो अंदर का text
    private fun childText(node: AccessibilityNodeInfo, depth: Int): String {
        if (depth > 3) return ""
        val parts = mutableListOf<String>()
        for (i in 0 until minOf(node.childCount, 8)) {
            val child = node.getChild(i) ?: continue
            if (child.isPassword) continue
            val text = ownText(child).ifEmpty { childText(child, depth + 1) }
            if (text.isNotEmpty()) parts.add(text)
            if (parts.size == 3) break
        }
        return parts.joinToString(" ")
    }

    // ---------- चीज़ ढूँढना ----------

    fun find(
        screen: NeviaSnapshot,
        viewId: String = "",
        label: String = "",
        anchor: String = ""
    ): NeviaNode? {
        if (viewId.isNotEmpty()) {
            val same = screen.nodes.filter { it.viewId == viewId }
            if (same.size == 1) return same[0]
            same.firstOrNull { it.label.equals(label, true) }?.let { return it }
        }
        if (label.isNotEmpty()) {
            screen.nodes.firstOrNull { it.label.equals(label, true) }?.let { return it }
            screen.nodes.firstOrNull { it.label.contains(label, true) }?.let { return it }
        }
        if (anchor.isNotEmpty()) {
            screen.nodes.firstOrNull { it.role != "text" && it.anchor.equals(anchor, true) }
                ?.let { return it }
        }
        return null
    }

    // ---------- काम करना ----------

    fun click(node: NeviaNode, confirmed: Boolean = false, onDone: (NeviaResult) -> Unit) {
        try {
            if (!node.info.refresh()) {
                onDone(NeviaResult(false, "वो चीज़ अब screen पर नहीं है"))
                return
            }
            var target: AccessibilityNodeInfo? = node.info
            var steps = 0
            while (target != null && !target.isClickable && steps < 5) {
                target = target.parent
                steps++
            }
            val words = node.label + " " + node.viewId + " " +
                (target?.let { ownText(it) + " " + childText(it, 0) } ?: "")
            if (!confirmed && isRisky(words)) {
                onDone(NeviaResult(false, "'${node.label}' दबाने से पहले आपकी हाँ चाहिए", true))
                return
            }
            val before = snapshot()?.signature
            var pressed = target?.takeIf { it.isClickable }
                ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
            if (!pressed) {
                val now = Rect()
                node.info.getBoundsInScreen(now)
                pressed = tap(now.exactCenterX(), now.exactCenterY())
            }
            if (!pressed) {
                onDone(NeviaResult(false, "Button दब नहीं पाया"))
                return
            }
            verify(before, onDone)
        } catch (e: Exception) {
            onDone(NeviaResult(false, "Click नहीं हो पाया"))
        }
    }

    // box अभी editable न हो (जैसे ChatGPT) तो पहले उसे दबाकर खोलते हैं
    fun type(node: NeviaNode?, text: String, onDone: (NeviaResult) -> Unit) {
        try {
            if (node?.password == true) {
                onDone(NeviaResult(false, "इस box में नहीं लिख सकती"))
                return
            }
            val own = node?.info?.takeIf { it.refresh() && it.isEditable }
            val ready = own ?: findInput()
            if (ready != null) {
                write(ready, text, onDone)
                return
            }
            val hint = findHint()
            val spot = Rect()
            hint?.getBoundsInScreen(spot)
            if (hint == null || !tap(spot.exactCenterX(), spot.exactCenterY())) {
                onDone(NeviaResult(false, "लिखने का box नहीं मिला"))
                return
            }
            later(1200) {
                val opened = findInput()
                if (opened == null) onDone(NeviaResult(false, "Box दबाया, पर लिखने की जगह नहीं खुली"))
                else write(opened, text, onDone)
            }
        } catch (e: Exception) {
            onDone(NeviaResult(false, "Text नहीं लिखा गया"))
        }
    }

    private fun all(): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 60 || out.size > 3000) return
            out.add(node)
            for (i in 0 until node.childCount) walk(node.getChild(i) ?: continue, depth + 1)
        }
        rootInActiveWindow?.let { walk(it, 0) }
        return out
    }

    private fun bottom(node: AccessibilityNodeInfo): Int =
        Rect().also { node.getBoundsInScreen(it) }.bottom

    // cursor वाला box; नहीं तो स्क्रीन के नीचे वाला box (साइड मेन्यू जैसे ऊपरी हिस्से छोड़कर)
    private fun findInput(): AccessibilityNodeInfo? {
        val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isEditable && !focused.isPassword) return focused
        val half = resources.displayMetrics.heightPixels / 2
        val boxes = all().filter { it.isEditable && it.isVisibleToUser && !it.isPassword }
        return boxes.filter { bottom(it) > half }.maxByOrNull { bottom(it) }
            ?: boxes.maxByOrNull { bottom(it) }
    }

    // "Ask ChatGPT", "Reply to ChatGPT", "Message" जैसा लिखा हुआ, screen के निचले हिस्से में
    private fun findHint(): AccessibilityNodeInfo? {
        val words = Regex("(?i)^(ask\\b|message\\b|type a|enter a prompt|reply to|कुछ भी पूछ|मैसेज लिख)")
        val half = resources.displayMetrics.heightPixels / 2
        return all().filter {
            it.isVisibleToUser && bottom(it) > half &&
                words.containsMatchIn(ownText(it))
        }.maxByOrNull { bottom(it) }
    }

    private fun write(box: AccessibilityNodeInfo, text: String, onDone: (NeviaResult) -> Unit) {
        box.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val value = Bundle()
        value.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, value)
        later(700) {
            if (written(box, text)) {
                onDone(NeviaResult(true, "लिख दिया"))
                return@later
            }
            // कुछ app सीधे लिखना नहीं मानतीं, तब उसी box में paste करते हैं
            val target = box.takeIf { it.refresh() } ?: findInput()
            if (target == null) {
                onDone(NeviaResult(false, "लिखने की जगह नहीं मिली"))
                return@later
            }
            target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val old = Bundle()
            old.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
            old.putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                target.text?.length ?: 0
            )
            target.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, old)
            val board = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            board.setPrimaryClip(ClipData.newPlainText("NEVIA", text))
            target.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            later(700) {
                val ok = written(target, text)
                onDone(NeviaResult(ok, if (ok) "लिख दिया" else "Box में text पक्का नहीं हुआ"))
            }
        }
    }

    private fun written(box: AccessibilityNodeInfo, text: String): Boolean {
        val now = if (box.refresh()) box else findInput() ?: return false
        return now.text?.toString()?.contains(text.trim()) == true
    }

    // लिखा हुआ prompt भेजो: स्क्रीन के नीचे वाला Send / Submit बटन दबाओ
    fun sendText(onDone: (NeviaResult) -> Unit) {
        try {
            val words = Regex("(?i)^(send|submit)\\b|भेज|send|submit")
            val half = resources.displayMetrics.heightPixels / 2
            val button = all().filter {
                it.isVisibleToUser && bottom(it) > half &&
                    (it.isClickable || it.parent?.isClickable == true) &&
                    (words.containsMatchIn(ownText(it)) ||
                        words.containsMatchIn(it.viewIdResourceName.orEmpty()))
            }.maxByOrNull { bottom(it) }
            if (button == null) {
                onDone(NeviaResult(false, "भेजने का बटन नहीं मिला"))
                return
            }
            val target = if (button.isClickable) button else button.parent
            val pressed = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
            if (!pressed) {
                val spot = Rect()
                button.getBoundsInScreen(spot)
                if (!tap(spot.exactCenterX(), spot.exactCenterY())) {
                    onDone(NeviaResult(false, "भेजने का बटन दब नहीं पाया"))
                    return
                }
            }
            later(1200) { onDone(NeviaResult(true, "भेज दिया")) }
        } catch (e: Exception) {
            onDone(NeviaResult(false, "भेजा नहीं जा सका"))
        }
    }

    // ---------- तस्वीर से पहचान ----------

    /** Android 11 या उससे नया। null का मतलब तस्वीर नहीं मिली */
    fun shot(onDone: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) {
            onDone(null)
            return
        }
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY, mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        val image = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                        buffer.close()
                        onDone(image)
                    }

                    override fun onFailure(errorCode: Int) = onDone(null)
                }
            )
        } catch (e: Exception) {
            onDone(null)
        }
    }

    // उस जगह वाले button पर क्या लिखा है
    fun wordsAt(x: Int, y: Int): String {
        val node = all().filter {
            it.isClickable && Rect().also { r -> it.getBoundsInScreen(r) }.contains(x, y)
        }.minByOrNull {
            Rect().also { r -> it.getBoundsInScreen(r) }.let { r -> r.width().toLong() * r.height() }
        } ?: return ""
        return ownText(node) + " " + childText(node, 0) + " " + node.viewIdResourceName.orEmpty()
    }

    fun tapAt(x: Int, y: Int): Boolean = tap(x.toFloat(), y.toFloat())

    // स्क्रीन पर डाउनलोड वाला बटन (छिपे हुए नाम से)
    private fun findDownloadButton(): AccessibilityNodeInfo? {
        val words = Regex("(?i)download|save|डाउनलोड|सेव")
        return all().firstOrNull {
            it.isVisibleToUser && (it.isClickable || it.parent?.isClickable == true) &&
                (words.containsMatchIn(it.contentDescription?.toString().orEmpty()) ||
                    words.containsMatchIn(it.viewIdResourceName.orEmpty()) ||
                    words.containsMatchIn(it.text?.toString().orEmpty()))
        }
    }

    // चैट में दिख रही सबसे बड़ी तस्वीर की जगह (खुली तस्वीर भी इसी में आती है)
    private fun pictureSpot(): Rect? {
        val metrics = resources.displayMetrics
        var best: Rect? = null
        all().forEach {
            if (!it.isVisibleToUser) return@forEach
            val r = Rect()
            it.getBoundsInScreen(r)
            val image = it.className?.toString()?.contains("Image") == true
            val large = r.width() > metrics.widthPixels / 3 && r.height() > metrics.heightPixels / 6
            if ((image || large) && (best == null || r.width() * r.height() > best!!.width() * best!!.height())) {
                best = r
            }
        }
        return best
    }

    // खुली या चैट वाली तस्वीर पर डाउनलोड दबाओ। न मिले तो तस्वीर को टैप करके पूरा खोलो, फिर दोबारा ढूँढो
    fun downloadPicture(onDone: (NeviaResult) -> Unit) {
        try {
            val first = findDownloadButton()
            if (first != null) {
                pressDownload(first, onDone)
                return
            }
            val spot = pictureSpot()
            if (spot == null) {
                onDone(NeviaResult(false, "तस्वीर नहीं मिली। चैट में तस्वीर दिखनी चाहिए"))
                return
            }
            if (!tap(spot.exactCenterX(), spot.exactCenterY())) {
                onDone(NeviaResult(false, "तस्वीर खोल नहीं पाई"))
                return
            }
            later(1800) {
                val second = findDownloadButton()
                if (second == null) onDone(NeviaResult(false, "तस्वीर खोली, पर डाउनलोड बटन नहीं मिला"))
                else pressDownload(second, onDone)
            }
        } catch (e: Exception) {
            onDone(NeviaResult(false, "डाउनलोड नहीं हो पाया"))
        }
    }

    private fun pressDownload(button: AccessibilityNodeInfo, onDone: (NeviaResult) -> Unit) {
        val target = if (button.isClickable) button else button.parent
        if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) {
            val spot = Rect()
            button.getBoundsInScreen(spot)
            if (!tap(spot.exactCenterX(), spot.exactCenterY())) {
                onDone(NeviaResult(false, "डाउनलोड बटन दब नहीं पाया"))
                return
            }
        }
        later(1500) { onDone(NeviaResult(true, "डाउनलोड का बटन दबा दिया")) }
    }

    fun scroll(down: Boolean, onDone: (NeviaResult) -> Unit) {
        try {
            val screen = snapshot()
            val list = screen?.nodes
                ?.filter { it.info.isScrollable }
                ?.maxByOrNull { it.bounds.width().toLong() * it.bounds.height() }
            val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            var moved = list?.info?.performAction(action) == true
            if (!moved) {
                val x = resources.displayMetrics.widthPixels / 2f
                val height = resources.displayMetrics.heightPixels
                val low = height * 0.75f
                val high = height * 0.3f
                moved = gesture(x, if (down) low else high, x, if (down) high else low, 350)
            }
            if (moved) verify(screen?.signature, onDone)
            else onDone(NeviaResult(false, "Scroll नहीं हुआ"))
        } catch (e: Exception) {
            onDone(NeviaResult(false, "Scroll नहीं हुआ"))
        }
    }

    fun back(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun home(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    // फ़ोन की स्क्रीन लॉक करो (Android 9 या उससे नया)
    fun lockScreen(): Boolean =
        android.os.Build.VERSION.SDK_INT >= 28 &&
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    fun openApp(name: String): NeviaResult {
        return try {
            val wanted = name.trim()
            if (wanted.isEmpty()) return NeviaResult(false, "App का नाम नहीं मिला")
            val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = packageManager.queryIntentActivities(query, 0)
                .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            val app = apps.firstOrNull { it.first.equals(wanted, true) }
                ?: apps.firstOrNull { it.first.contains(wanted, true) }
            val intent = app?.let { packageManager.getLaunchIntentForPackage(it.second) }
                ?: return NeviaResult(false, "ये app नहीं मिली")
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            NeviaResult(true, "App खोलने को कहा है")
        } catch (e: Exception) {
            NeviaResult(false, "App नहीं खुली")
        }
    }

    fun openUrl(url: String): NeviaResult {
        return try {
            val link = Uri.parse(url.trim())
            if (link.scheme != "https" && link.scheme != "http") {
                return NeviaResult(false, "ये web link नहीं है")
            }
            startActivity(
                Intent(Intent.ACTION_VIEW, link).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            NeviaResult(true, "Link खोलने को कहा है")
        } catch (e: Exception) {
            NeviaResult(false, "Link नहीं खुला")
        }
    }

    fun pause(millis: Long, onDone: () -> Unit) = later(millis.coerceIn(100, 10_000), onDone)

    // ---------- अंदर के helpers ----------

    private fun later(millis: Long, work: () -> Unit) {
        main.postDelayed({ work() }, millis)
    }

    private fun verify(before: Int?, onDone: (NeviaResult) -> Unit) {
        later(1200) {
            val after = snapshot()?.signature
            val changed = before != null && after != null && before != after
            onDone(NeviaResult(changed, if (changed) "हो गया" else "Screen नहीं बदली"))
        }
    }

    private fun isRisky(text: String): Boolean =
        text.lowercase().split(Regex("[^\\p{L}\\p{M}]+")).any { it in riskyWords }

    private fun tap(x: Float, y: Float): Boolean = gesture(x, y, x, y, 60)

    private fun gesture(x1: Float, y1: Float, x2: Float, y2: Float, millis: Long): Boolean {
        val width = resources.displayMetrics.widthPixels
        if (x1 < 0 || y1 < 0 || x2 < 0 || y2 < 0 || x1 > width || x2 > width) return false
        val path = Path()
        path.moveTo(x1, y1)
        if (x1 != x2 || y1 != y2) path.lineTo(x2, y2)
        val stroke = GestureDescription.StrokeDescription(path, 0, millis)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    companion object {
        private const val MAX_NODES = 50

        private val riskyWords = setOf(
            "pay", "payment", "send", "delete", "remove", "submit", "allow", "otp", "buy",
            "order", "purchase", "transfer", "confirm", "uninstall",
            "भेजें", "भेजो", "भुगतान", "हटाएं", "हटाएँ", "मिटाएं", "मिटाएँ", "अनुमति", "ओटीपी"
        )

        /** null का मतलब: Accessibility चालू नहीं है */
        @Volatile
        var active: NeviaAccessibilityService? = null
            private set

        // NEVIA से पहले कौन सी app खुली थी
        @Volatile
        var lastActivePackage: String = ""
            private set
    }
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
