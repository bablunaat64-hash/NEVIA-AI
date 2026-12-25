package com.rupnath.nevia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

// HomeScreen और बबल के बीच पुल
object NeviaBridge {
    var stopLive: (() -> Unit)? = null
}

class NeviaOverlayService : Service() {
    companion object {
        // बबल का साइज़ यहाँ से बदलें
        private const val SIZE = 112

        @Volatile var running = false
            private set

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, NeviaOverlayService::class.java))
            } catch (e: Exception) {
                Toast.makeText(context, "बबल शुरू नहीं हुआ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private lateinit var windows: WindowManager
    private var root: View? = null
    private var actions: View? = null
    private var recognizer: SpeechRecognizer? = null
    // नीचे बीच में दिखने वाला बंद करने वाला X
    private var closeZone: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopAllWork()
            stopSelf()
            return START_NOT_STICKY
        }
        windows = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            foreground()
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        if (root == null) {
            if (Settings.canDrawOverlays(this)) showBubble()
            else toast("बबल के लिए Settings में Display over other apps चालू करें")
        }
        return START_NOT_STICKY
    }

    private fun foreground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("nevia_live", "NEVIA", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, javaClass).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE
        )
        val note = Notification.Builder(this, "nevia_live")
            .setSmallIcon(R.drawable.ic_nevia)
            .setContentTitle("NEVIA चालू है")
            .addAction(Notification.Action.Builder(null, "बंद करें", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(7, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(7, note)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showBubble() {
        val params = WindowManager.LayoutParams(
            -2, -2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        val prefs = getSharedPreferences("nevia_bubble", MODE_PRIVATE)
        params.x = prefs.getInt("x", 0)
        params.y = prefs.getInt("y", dp(240))

        val box = LinearLayout(this)
        box.gravity = Gravity.CENTER_VERTICAL
        val orb = NeviaOrbView(this)
        box.addView(orb, LinearLayout.LayoutParams(dp(SIZE), dp(SIZE)))

        val bar = LinearLayout(this)
        bar.visibility = View.GONE
        actions = bar
        fun button(icon: Int, name: String, onTap: () -> Unit) {
            val b = ImageButton(this)
            b.setImageResource(icon)
            b.contentDescription = name
            b.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#EE180E66"))
                setStroke(dp(1), Color.parseColor("#8B3DFF"))
            }
            b.setOnClickListener { onTap() }
            val size = LinearLayout.LayoutParams(dp(48), dp(48))
            size.marginStart = dp(6)
            bar.addView(b, size)
        }
        button(R.drawable.ic_bubble_mic, "माइक") {
            bar.visibility = View.GONE
            listen()
        }
        button(R.drawable.ic_bubble_back, "पीछे") { NeviaAccessibilityService.active?.back() }
        button(R.drawable.ic_bubble_stop, "रोको") { stopAllWork() }
        box.addView(bar)

        // नीचे बीच का X: बबल को खींचकर यहाँ छोड़ें तो बबल बंद हो
        val close = TextView(this).apply {
            text = "✕"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CCB0C4FF"))
            }
            visibility = View.GONE
        }
        val closeParams = WindowManager.LayoutParams(
            dp(80), dp(80),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        windows.addView(close, closeParams)
        closeZone = close

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        orb.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        moved = true
                        close.visibility = View.VISIBLE
                    }
                    if (moved) {
                        val screen = resources.displayMetrics
                        params.x = (startX + dx.toInt()).coerceIn(0, screen.widthPixels - dp(SIZE))
                        params.y = (startY + dy.toInt()).coerceIn(0, screen.heightPixels - dp(SIZE))
                        windows.updateViewLayout(box, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    close.visibility = View.GONE
                    if (moved) {
                        if (isOverCloseZone(params)) {
                            // X पर छोड़ा: बबल और सर्विस बंद
                            stopBubbleCompletely()
                            return@setOnTouchListener true
                        }
                        prefs.edit().putInt("x", params.x).putInt("y", params.y).apply()
                    } else {
                        bar.visibility =
                            if (bar.visibility == View.GONE) View.VISIBLE else View.GONE
                    }
                }
            }
            true
        }
        windows.addView(box, params)
        root = box
    }

    // बबल का केंद्र नीचे X के इलाके में है या नहीं
    private fun isOverCloseZone(params: WindowManager.LayoutParams): Boolean {
        val metrics = resources.displayMetrics
        val centerX = params.x + dp(SIZE) / 2
        val centerY = params.y + dp(SIZE) / 2
        val zoneCenterX = metrics.widthPixels / 2
        val zoneTop = metrics.heightPixels - dp(200)
        val inX = abs(centerX - zoneCenterX) < dp(70)
        val inY = centerY > zoneTop
        return inX && inY
    }

    // बबल, X और सर्विस तीनों बंद, और Live भी रुके
    private fun stopBubbleCompletely() {
        NeviaBridge.stopLive?.invoke()
        stopAllWork()
        stopSelf()
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    // पहले Live बंद, फिर आवाज़ से text, फिर NeviaAgent
    private fun listen() {
        NeviaBridge.stopLive?.invoke()
        release()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("फ़ोन में speech recognition नहीं है")
            return
        }
        val speech = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = speech
        NeviaOrbView.liveState = 1
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val command = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                release()
                if (command.isNotBlank()) {
                    toast(NeviaAgent.start(applicationContext, command, NeviaMode.STEP))
                }
            }
            override fun onError(error: Int) {
                release()
                toast("सुनाई नहीं दिया, फिर माइक दबाइए")
            }
            override fun onReadyForSpeech(params: Bundle?) { toast("बोलिए...") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speech.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        )
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
        NeviaOrbView.liveState = 0
    }

    private fun stopAllWork() {
        actions?.visibility = View.GONE
        release()
        NeviaBridge.stopLive?.invoke()
        NeviaAgent.stop()
    }

    override fun onDestroy() {
        running = false
        release()
        root?.let { windows.removeView(it) }
        root = null
        closeZone?.let { windows.removeView(it) }
        closeZone = null
        super.onDestroy()
    }
}
