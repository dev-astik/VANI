
package com.example.vani.overlay

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.os.Build

class VoiceListener(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onFailure: () -> Unit
) {

    private val tag = "VoiceListener"

    private var recognizer: SpeechRecognizer? = null
    private var stopped = false

    private val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

            putExtra(
                RecognizerIntent.EXTRA_CALLING_PACKAGE,
                context.packageName
            )

            // Enable multilingual recognition on Android 14+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {

                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION,
                    true
                )

                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,
                    RecognizerIntent.LANGUAGE_SWITCH_BALANCED
                )

                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                    arrayListOf(
                        "en-IN",
                        "hi-IN"
                    )
                )
            }
        }

    private val listener = object : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) {}

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {

            if (stopped) return

            val text = partialResults
                ?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )
                ?.firstOrNull()

            if (!text.isNullOrBlank()) {
                onPartial(text)
            }
        }

        override fun onResults(results: Bundle?) {

            if (stopped) return

            // Prevent additional callbacks for this session.
            stopped = true

            val text = results
                ?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )
                ?.firstOrNull()

            if (text.isNullOrBlank()) {
                Log.w(tag, "Recognition returned empty results")
                onFailure()
            } else {
                Log.d(tag, "Final recognized text: $text")
                onFinal(text)
            }
        }

        override fun onError(error: Int) {

            if (stopped) return

            // Ignore any later callbacks from this session.
            stopped = true

            Log.w(tag, "Recognition error: $error")

            onFailure()
        }
    }

    /** Must be called on the main thread. */
    fun start() {

        stopped = false

        destroyRecognizer()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {

            Log.e(
                tag,
                "Speech recognition not available on this device"
            )

            stopped = true
            onFailure()
            return
        }

        try {

            recognizer =
                SpeechRecognizer.createSpeechRecognizer(context).apply {

                    setRecognitionListener(listener)
                    startListening(intent)
                }

        } catch (error: Exception) {

            stopped = true

            Log.e(
                tag,
                "Could not start speech recognition",
                error
            )

            onFailure()
        }
    }

    /** Must be called on the main thread. */
    fun stop() {

        stopped = true
        destroyRecognizer()
    }

    private fun destroyRecognizer() {

        recognizer?.apply {

            try {
                cancel()
                destroy()

            } catch (error: Exception) {

                Log.w(
                    tag,
                    "Error destroying recognizer",
                    error
                )
            }
        }

        recognizer = null
    }
}
