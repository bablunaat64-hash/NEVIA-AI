package com.rupnath.nevia

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import java.net.URLEncoder

// YouTube चलाना, रोकना और screen scroll करना। main thread से ही बुलाएँ
object NeviaVideo {
    const val HINT = "Exactly one of: 'play <what to watch>', 'pause', 'resume', 'next', " +
        "'forward', 'rewind', 'fullscreen', 'skip ad', 'scroll down', 'scroll up', " +
        "'keep scrolling down', 'keep scrolling up', 'stop scrolling'"

    // नया नंबर = पुराना लगातार scroll बंद
    private var round = 0

    fun run(context: Context, command: String, onResult: (String) -> Unit) {
        val cmd = command.trim().lowercase()
        round++
        when {
            cmd.startsWith("play ") -> play(context, command.trim().substring(5), onResult)
            cmd == "pause" -> onResult(key(context, KeyEvent.KEYCODE_MEDIA_PAUSE, "रोकने को कहा है"))
            cmd == "resume" -> onResult(key(context, KeyEvent.KEYCODE_MEDIA_PLAY, "चलाने को कहा है"))
            cmd == "next" -> onResult(key(context, KeyEvent.KEYCODE_MEDIA_NEXT, "अगला लगाने को कहा है"))
            cmd == "forward" ->
                onResult(key(context, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, "आगे करने को कहा है"))
            cmd == "rewind" ->
                onResult(key(context, KeyEvent.KEYCODE_MEDIA_REWIND, "पीछे करने को कहा है"))
            cmd == "stop scrolling" -> onResult("Scroll रोक दिया")
            else -> screen(cmd, onResult)
        }
    }

    private fun screen(cmd: String, onResult: (String) -> Unit) {
        val service = NeviaAccessibilityService.active
        if (service == null) {
            onResult("Accessibility बंद है। Settings में NEVIA को चालू कीजिए")
            return
        }
        when (cmd) {
            "scroll down" -> service.scroll(true) { onResult(it.message) }
            "scroll up" -> service.scroll(false) { onResult(it.message) }
            "keep scrolling down", "keep scrolling up" -> {
                keep(service, cmd.endsWith("down"), round, 0, 0)
                onResult("Scroll शुरू किया है। रोकने के लिए 'रुको' बोलिए")
            }
            "fullscreen" -> press(service, listOf("full screen", "fullscreen"), true, onResult)
            "skip ad" -> press(service, listOf("skip ad", "skip", "छोड़ें"), true, onResult)
            else -> onResult("यह command नहीं पहचानी गई")
        }
    }

    // 'रुको' तक scroll; list ख़त्म हो या 100 बार हो जाए तो अपने आप बंद
    private fun keep(
        service: NeviaAccessibilityService, down: Boolean, mine: Int, count: Int, failed: Int
    ) {
        if (mine != round || count >= 100 || failed >= 3) return
        service.scroll(down) { result ->
            service.pause(800) {
                keep(service, down, mine, count + 1, if (result.ok) 0 else failed + 1)
            }
        }
    }

    // player के button छिप जाते हैं, इसलिए न मिलें तो player को एक बार छूते हैं
    private fun press(
        service: NeviaAccessibilityService,
        names: List<String>,
        retry: Boolean,
        onResult: (String) -> Unit
    ) {
        val nodes = service.snapshot()?.nodes.orEmpty()
        val button = nodes.firstOrNull { node ->
            node.role == "button" && names.any { node.label.contains(it, true) }
        }
        if (button != null) {
            service.click(button) { onResult(it.message) }
            return
        }
        val player = nodes.firstOrNull { it.label.contains("video player", true) }
        if (retry && player != null) {
            service.click(player) { press(service, names, false, onResult) }
        } else {
            onResult("वह button screen पर नहीं मिला")
        }
    }

    private fun play(context: Context, query: String, onResult: (String) -> Unit) {
        val url = "https://www.youtube.com/results?search_query=" +
            URLEncoder.encode(query.trim(), "UTF-8")
        val service = NeviaAccessibilityService.active
        if (service == null) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            onResult("सिर्फ़ search खोली है, कुछ चल नहीं रहा। Accessibility चालू कीजिए")
            return
        }
        // YouTube सामने होने पर भी NEVIA सुनती रहे
        NeviaOverlayService.start(context)
        if (!service.openUrl(url).ok) {
            onResult("YouTube नहीं खुला")
            return
        }
        val words = query.lowercase().split(" ").filter { it.length >= 3 }
        service.pause(1500) { pick(service, words, 1, onResult) }
    }

    // नाम मिलता video पहले, वरना नतीजों का पहला video; ad और Shorts नहीं
    private fun pick(
        service: NeviaAccessibilityService,
        words: List<String>,
        attempt: Int,
        onResult: (String) -> Unit
    ) {
        val screen = service.snapshot()
        val videos = if (screen?.packageName?.contains("youtube") == true) {
            screen.nodes.filter { isVideo(it) }
        } else emptyList()
        val card = videos.firstOrNull { node -> words.any { node.label.contains(it, true) } }
            ?: videos.firstOrNull()
        when {
            card != null -> service.click(card, true) { result ->
                onResult(
                    if (result.ok) "Video पर दबा दिया है। आवाज़ आने में कुछ सेकंड लग सकते हैं"
                    else "Video नहीं खुल पाया"
                )
            }
            attempt < 5 -> service.pause(800) { pick(service, words, attempt + 1, onResult) }
            else -> onResult("Search खुली है, पर video नहीं चुन पाई। कुछ चल नहीं रहा")
        }
    }

    private fun isVideo(node: NeviaNode): Boolean {
        if (node.role == "input" || node.role == "list") return false
        val label = node.label.lowercase()
        if (label.length < 20) return false
        if (listOf("sponsored", "shorts", "install").any { label.contains(it) }) return false
        return listOf("views", "play video", "minutes", " ago", "बार देखा").any { label.contains(it) }
    }

    private fun key(context: Context, code: Int, answer: String): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return answer
    }
}
