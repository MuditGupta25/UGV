package com.muditgupta.ugvcontrol

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class VoiceController(
    private val activity: Activity,
    private val listener: Listener
) {
    interface Listener {
        fun onSpeechRecognized(text: String)
        fun onVoiceStatusChanged(active: Boolean, message: String)
    }

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    var isActive = false
        private set

    private val restartRunnable = Runnable {
        startRecognitionSession()
    }

    fun startListening() {
        if (isActive) return

        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            listener.onVoiceStatusChanged(
                false,
                "Speech recognition is unavailable"
            )
            return
        }

        isActive = true

        recognizer = SpeechRecognizer.createSpeechRecognizer(activity)

        recognizer?.setRecognitionListener(object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                listener.onVoiceStatusChanged(true, "Listening...")
            }

            override fun onBeginningOfSpeech() {
                listener.onVoiceStatusChanged(true, "Hearing your command...")
            }

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                listener.onVoiceStatusChanged(true, "Processing...")
            }

            override fun onError(error: Int) {
                if (!isActive) return

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    stopListening()
                    listener.onVoiceStatusChanged(
                        false,
                        "Microphone permission required"
                    )
                    return
                }

                scheduleRestart(600)
            }

            override fun onResults(results: Bundle?) {
                if (!isActive) return

                val matches = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )

                val recognised = matches?.firstOrNull()

                if (!recognised.isNullOrBlank()) {
                    listener.onSpeechRecognized(recognised)
                }

                scheduleRestart(400)
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        listener.onVoiceStatusChanged(true, "Starting voice recognition...")
        scheduleRestart(300)
    }

    private fun scheduleRestart(delay: Long) {
        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, delay)
    }

    private fun startRecognitionSession() {
        if (!isActive) return

        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }

            recognizer?.startListening(intent)

        } catch (_: Exception) {
            scheduleRestart(1000)
        }
    }

    fun stopListening() {
        isActive = false
        handler.removeCallbacks(restartRunnable)

        try {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }

        recognizer = null

        listener.onVoiceStatusChanged(false, "Voice control OFF")
    }
}
