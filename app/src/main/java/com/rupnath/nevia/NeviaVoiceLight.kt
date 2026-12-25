package com.rupnath.nevia

import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager

// Accessibility के सहारे हर ऐप के ऊपर कैमरे वाली रोशनी
object NeviaVoiceLight {
    // phone पर जगह ठीक न लगे तो ये दो अंक बदलेंगे
    private const val HEIGHT_DP = 72
    private const val CAMERA_Y = 0.25f

    private var view: NeviaWaveView? = null
    private var windows: WindowManager? = null

    fun show(state: NeviaState) {
        val service = NeviaAccessibilityService.active
        if (service == null) {
            hide()
            return
        }
        view?.let {
            if (it.context === service) {
                if (it.mode != state) it.mode = state
                return
            }
            hide()
        }
        val wave = NeviaWaveView(service)
        wave.cameraY = CAMERA_Y
        wave.mode = state

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (HEIGHT_DP * service.resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // छूना आर-पार जाता है, इसलिए notification पट्टी नहीं अटकती
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP
        if (Build.VERSION.SDK_INT >= 30) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
        } else if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        try {
            val manager = service.getSystemService(WindowManager::class.java)
            manager.addView(wave, params)
            windows = manager
            view = wave
        } catch (e: Exception) {
            view = null
        }
    }

    fun hide() {
        val old = view ?: return
        view = null
        try {
            windows?.removeViewImmediate(old)
        } catch (e: Exception) {
        }
        windows = null
    }
}
