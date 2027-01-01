package com.rupnath.nevia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// HomeScreen और service के बीच पुल
object NeviaBridge {
    var stopLive: (() -> Unit)? = null
}

// Live अब यहाँ चलती है, इसलिए दूसरी ऐप में भी सुनती रहती है
class NeviaOverlayService : Service() {
    companion object {
        private const val CHANNEL = "nevia_live"
        private const val ACTION_STOP = "STOP"
        private const val MAX_RETRY = 3
        private const val ACTION_SLEEP = "SLEEP"
        private const val IDLE_MS = 35_000L

        // "जी बॉस" की recording बज रही हो तो mic की आवाज़ AI को नहीं जाती
        @Volatile var greeting = false
            private set

        @Volatile var running = false
            private set
        var liveOn by mutableStateOf(false)
            private set
        var state by mutableStateOf(NeviaState.Idle)
            private set
        var message by mutableStateOf("")
            private set
        var createRequest by mutableStateOf<String?>(null)

        // Chat screen के लिए: बदलती चैट, बनता हुआ जवाब और हालत
        var chatVersion by mutableStateOf(0)
            private set
        var chatPartial by mutableStateOf("")
            private set
        var chatWaiting by mutableStateOf(false)
            private set
        var chatSpeaking by mutableStateOf(false)
            private set
        var chatError by mutableStateOf("")

        private var instance: NeviaOverlayService? = null

        // Live जुड़ने तक लिखे हुए message यहाँ रुकते हैं
        private val queued = mutableListOf<String>()

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, NeviaOverlayService::class.java))
            } catch (e: Exception) {
                endChat()
                Toast.makeText(context, "Live शुरू नहीं हुई", Toast.LENGTH_SHORT).show()
            }
        }

        // Settings में switch या शब्द बदलने पर
        fun applyWake(context: Context) {
            if (NeviaHotword.enabled(context)) {
                context.startForegroundService(
                    Intent(context, NeviaOverlayService::class.java).setAction(ACTION_SLEEP)
                )
            } else if (!liveOn) {
                instance?.shutDown()
            }
        }

        fun finishLive() {
            instance?.end()
        }

        private fun addChat(role: String, text: String) {
            NeviaBrain.addLive(role, text)
            if (role != "user") chatWaiting = false
            chatVersion++
        }

        // लिखा message: पूरी Live चालू होती है (mic के साथ), फिर message उसी को जाता है
        fun sendChat(context: Context, text: String) {
            val app = context.applicationContext
            if (NeviaKey.load(app) == null) return
            NeviaBrain.load(app)
            NeviaVoice.stop()
            chatError = ""
            chatWaiting = true
            if (liveOn && instance?.live?.sendText(text) == true) return
            queued.add(text)
            if (!liveOn) start(app)
        }

        // जो जवाब आना बाकी था उसे छोड़ते हैं, Live बंद नहीं होती
        fun endChat() {
            queued.clear()
            chatPartial = ""
            chatWaiting = false
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var live: NeviaLive? = null
    private var hotword: NeviaHotword? = null
    private var tries = 0
    private var stateSince = 0L
    private var player: MediaPlayer? = null

    // हर सेकंड देखती है कि अब सोना है या नहीं
    private val idleCheck = object : Runnable {
        override fun run() {
            if (!liveOn || !wakeOn()) return
            val now = System.currentTimeMillis()
            if (state == NeviaState.Speaking || NeviaVoiceNote.recording || NeviaCamera.isOpen) {
                stateSince = now
            }
            val quiet = now - maxOf(stateSince, NeviaWake.lastActivity)
            // नींद आने पर चल रहा phone task बंद नहीं होता
            if (quiet > IDLE_MS) end(stopTask = false)
            else handler.postDelayed(this, 1000)
        }
    }

    private fun wakeOn() = NeviaHotword.enabled(this)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            foreground(sleeping = intent?.action == ACTION_SLEEP && !liveOn)
        } catch (e: Exception) {
            message = "Live शुरू नहीं हुई"
            endChat()
            stopSelf()
            return START_NOT_STICKY
        }
        instance = this
        running = true
        if (intent?.action == ACTION_STOP) {
            // जागी हो तो सो जाए, सोई हो तो पूरी बंद
            if (liveOn) end() else {
                NeviaHotword.setEnabled(this, false)
                shutDown()
            }
        } else if (intent?.action == ACTION_SLEEP) {
            if (!liveOn) sleepListen()
        } else if (!liveOn) begin()
        return START_NOT_STICKY
    }

    private fun foreground(sleeping: Boolean) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "NEVIA", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, javaClass).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (sleeping) "\"${NeviaHotword.word(this)}\" बोलिए" else "NEVIA सुन रही है"
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_nevia)
            .setContentTitle(title)
            .addAction(Notification.Action.Builder(null, "बंद करें", stop).build())
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setContentIntent(
                PendingIntent.getActivity(this, 2, it, PendingIntent.FLAG_IMMUTABLE)
            )
        }
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(7, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(7, builder.build())
        }
    }

    // हालत बदले तो रोशनी भी बदले
    private fun show(new: NeviaState) {
        if (new != state) stateSince = System.currentTimeMillis()
        state = new
        NeviaVoiceLight.show(new)
    }

    private fun stopHotword() {
        hotword?.stop()
        hotword = null
    }

    // सोई हुई हालत: सिर्फ़ जगाने वाला शब्द सुनना
    private fun sleepListen() {
        foreground(sleeping = true)
        stopHotword()
        hotword = NeviaHotword(
            this,
            onWake = {
                if (hotword != null && !liveOn) {
                    foreground(sleeping = false)
                    // पहले recording तुरंत बजती है, Live साथ-साथ जुड़ती है
                    playGreeting()
                    begin(greet = false)
                }
            },
            onError = {
                Toast.makeText(this, it, Toast.LENGTH_LONG).show()
                shutDown()
            }
        ).also { it.start() }
    }

    private fun playGreeting() {
        stopGreeting()
        val sound = MediaPlayer.create(this, R.raw.ji_boss) ?: return
        player = sound
        greeting = true
        sound.setOnCompletionListener { stopGreeting() }
        sound.setOnErrorListener { _, _, _ ->
            stopGreeting()
            true
        }
        sound.start()
    }

    private fun stopGreeting() {
        player?.release()
        player = null
        greeting = false
    }

    private fun begin(greet: Boolean = true) {
        handler.removeCallbacksAndMessages(null)
        stopHotword()
        val key = NeviaKey.load(this)
        if (key == null) {
            end("Gemini key नहीं मिली")
            return
        }
        NeviaVoice.stop()
        // Chat कभी न खुली हो, तब भी Live की बातें सेव हों
        NeviaBrain.load(this)
        tries = 0
        liveOn = true
        show(NeviaState.Thinking)
        message = "जुड़ रही हूँ..."
        live = NeviaLive(
            applicationContext,
            onState = {
                if (it == NeviaState.Listening) tries = 0
                show(it)
                message = if (it == NeviaState.Speaking) "बोल रही हूँ..." else "सुन रही हूँ, Boss..."
            },
            onError = { error ->
                // connection टूटे तो 3 बार दोबारा जोड़ो
                if (chatWaiting) {
                    chatWaiting = false
                    chatError = "जवाब नहीं आया, message फिर से भेजिए"
                }
                if (tries < MAX_RETRY) {
                    tries++
                    show(NeviaState.Thinking)
                    message = "दोबारा जुड़ रही हूँ..."
                    handler.postDelayed({
                        live?.start(key)
                        sendQueued()
                    }, 1500)
                } else {
                    end(error)
                }
            },
            onLiveText = { role, text -> addChat(role, text) },
            onCreate = {
                createRequest = it
                packageManager.getLaunchIntentForPackage(packageName)?.let { app ->
                    startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                end()
            }
        )
        live?.onPartial = { chatPartial = it }
        // जागने पर याद दिलाने वाली बात "जी बॉस" के ऊपर न बोले
        live?.remindOnStart = greet
        // "बंद हो जाओ" सुनते ही, जवाब का इंतज़ार किए बिना
        NeviaWake.onBye = { handler.post { if (liveOn) end(stopTask = false) } }
        live?.start(key)
        NeviaWake.keepAwake()
        sendQueued()
        stateSince = System.currentTimeMillis()
        handler.postDelayed(idleCheck, 1000)
    }

    private fun sendQueued() {
        val session = live ?: return
        val waiting = queued.toList()
        queued.clear()
        waiting.forEach { session.sendText(it) }
    }

    private fun end(error: String = "", stopTask: Boolean = true) {
        handler.removeCallbacksAndMessages(null)
        stopGreeting()
        live?.stop()
        live = null
        liveOn = false
        endChat()
        state = if (error.isEmpty()) NeviaState.Idle else NeviaState.Error
        NeviaVoiceLight.hide()
        message = error
        if (error.isEmpty() && stopTask) NeviaAgent.stop()
        NeviaBridge.stopLive?.invoke()
        // mic पूरी तरह छूटने के बाद wake word सुनना शुरू
        if (wakeOn()) handler.postDelayed({ sleepListen() }, 800)
        else shutDown()
    }

    private fun shutDown() {
        handler.removeCallbacksAndMessages(null)
        stopHotword()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopHotword()
        stopGreeting()
        live?.stop()
        live = null
        liveOn = false
        NeviaVoiceLight.hide()
        running = false
        instance = null
        super.onDestroy()
    }
}
