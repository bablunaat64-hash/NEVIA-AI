package com.rupnath.nevia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

class NeviaEars(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var systemMuted = false

    // Start वाली beep के समय system sound धीमा रखते हैं, फिर वापस चालू
    private fun muteSystemSound() {
        try {
            if (!audio.isStreamMute(AudioManager.STREAM_SYSTEM)) {
                audio.setStreamMute(AudioManager.STREAM_SYSTEM, true)
                systemMuted = true
            }
        } catch (e: SecurityException) {
            // Permission न हो तो बस beep आएगी, app नहीं रुकेगा
        }
    }

    private fun restoreSystemSound() {
        if (systemMuted) {
            try {
                audio.setStreamMute(AudioManager.STREAM_SYSTEM, false)
            } catch (e: SecurityException) {
            }
            systemMuted = false
        }
    }

    fun start(onReady: () -> Unit, onText: (String) -> Unit, onError: (String) -> Unit) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("इस फ़ोन में speech recognition नहीं मिला")
            return
        }
        val speech = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speech
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                // beep इसके आसपास बजती है, थोड़ी देर बाद sound वापस
                main.postDelayed({ restoreSystemSound() }, 600)
                onReady()
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                stop()
                if (text.isNullOrBlank()) onError("सुनाई नहीं दिया, फिर बोलिए") else onText(text)
            }

            override fun onError(error: Int) {
                stop()
                onError(
                    when (error) {
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Internet check कीजिए"
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "सुनाई नहीं दिया, फिर बोलिए"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mic की permission दीजिए"
                        else -> "Mic में दिक्कत आई ($error)"
                    }
                )
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")

        muteSystemSound()
        speech.startListening(intent)
    }

    fun stop() {
        recognizer?.destroy()
        recognizer = null
        main.removeCallbacksAndMessages(null)
        restoreSystemSound()
    }
}

@Composable
fun rememberNeviaMic(
    onListening: () -> Unit,
    onText: (String) -> Unit,
    onError: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val listening by rememberUpdatedState(onListening)
    val heard by rememberUpdatedState(onText)
    val failed by rememberUpdatedState(onError)
    val ears = remember { NeviaEars(context) }
    DisposableEffect(ears) { onDispose { ears.stop() } }

    fun begin() = ears.start({ listening() }, { heard(it) }, { failed(it) })

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) begin() else failed("Mic की permission के बिना सुन नहीं सकती")
    }

    return {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) begin() else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
}
