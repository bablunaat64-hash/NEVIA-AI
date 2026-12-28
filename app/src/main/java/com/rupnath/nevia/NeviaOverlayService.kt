package com.rupnath.nevia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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

        // सिर्फ़ लिखकर पूछने वाली Live, इसमें mic बंद रहता है
        private var chatLive: NeviaLive? = null

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, NeviaOverlayService::class.java))
            } catch (e: Exception) {
                Toast.makeText(context, "Live शुरू नहीं हुई", Toast.LENGTH_SHORT).show()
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

        // Chat में लिखा message, जवाब Live वाली आवाज़ में आता है
        fun sendChat(context: Context, text: String) {
            val app = context.applicationContext
            val key = NeviaKey.load(app) ?: return
            NeviaBrain.load(app)
            NeviaVoice.stop()
            chatError = ""
            chatWaiting = true
            // पूरी Live पहले से चल रही हो तो उसी को भेजो
            instance?.live?.let {
                if (liveOn && it.sendText(text)) return
            }
            chatLive?.let {
                if (it.sendText(text)) return
            }
            val session = NeviaLive(
                app,
                onState = { chatSpeaking = it == NeviaState.Speaking },
                onError = { error ->
                    // खाली बैठी connection बंद हो तो error नहीं दिखाते
                    if (chatWaiting) chatError = error
                    endChat()
                },
                onLiveText = { role, said -> addChat(role, said) },
                onCreate = { createRequest = it }
            )
            session.onPartial = { chatPartial = it }
            chatLive = session
            session.start(key, listen = false)
            session.sendText(text)
        }

        fun endChat() {
            val session = chatLive
            chatLive = null
            session?.stop()
            chatPartial = ""
            chatWaiting = false
            chatSpeaking = false
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var live: NeviaLive? = null
    private var tries = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            foreground()
        } catch (e: Exception) {
            message = "Live शुरू नहीं हुई"
            stopSelf()
            return START_NOT_STICKY
        }
        instance = this
        running = true
        if (intent?.action == ACTION_STOP) end()
        else if (!liveOn) begin()
        return START_NOT_STICKY
    }

    private fun foreground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "NEVIA", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, javaClass).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_nevia)
            .setContentTitle("NEVIA सुन रही है")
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
        state = new
        NeviaVoiceLight.show(new)
    }

    private fun begin() {
        val key = NeviaKey.load(this)
        if (key == null) {
            end("Gemini key नहीं मिली")
            return
        }
        NeviaVoice.stop()
        endChat()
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
                if (tries < MAX_RETRY) {
                    tries++
                    show(NeviaState.Thinking)
                    message = "दोबारा जुड़ रही हूँ..."
                    handler.postDelayed({ live?.start(key) }, 1500)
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
        live?.start(key)
    }

    private fun end(error: String = "") {
        handler.removeCallbacksAndMessages(null)
        live?.stop()
        live = null
        liveOn = false
        state = if (error.isEmpty()) NeviaState.Idle else NeviaState.Error
        NeviaVoiceLight.hide()
        message = error
        if (error.isEmpty()) NeviaAgent.stop()
        NeviaBridge.stopLive?.invoke()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        live?.stop()
        live = null
        liveOn = false
        NeviaVoiceLight.hide()
        running = false
        instance = null
        super.onDestroy()
    }
}
