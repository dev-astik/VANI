
package com.example.vani.commands

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object Speaker {

    private const val TAG = "VaniSpeaker"

    private const val PREFS = "vani_prefs"
    private const val KEY_ENABLED = "voice_replies"

    private val main = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var ready = false
    private var initializing = false

    private data class PendingSpeech(
        val text: String,
        val language: VaniLanguage,
        val onDone: () -> Unit
    )

    private val waiting = ArrayList<PendingSpeech>()

    private val callbacks =
        ConcurrentHashMap<String, () -> Unit>()

    fun isEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {

        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()

        if (!enabled) {
            stop()
        }
    }

    // ---------- Public speech function ----------

    fun speak(
        context: Context,
        text: String,
        language: VaniLanguage = VaniLanguage.ENGLISH,
        onDone: () -> Unit = {}
    ) {

        val app = context.applicationContext

        if (!isEnabled(app)) {

            // Keep the UI visible long enough to read the response.
            main.postDelayed(
                { onDone() },
                (text.length * 45L).coerceIn(1500L, 6000L)
            )

            return
        }

        main.post {

            val engine = tts

            if (engine != null && ready) {

                say(
                    engine,
                    text,
                    language,
                    onDone
                )

            } else {

                waiting.add(
                    PendingSpeech(
                        text = text,
                        language = language,
                        onDone = onDone
                    )
                )

                if (!initializing) {
                    startEngine(app)
                }
            }
        }
    }

    // ---------- Stop speech ----------

    fun stop() {

        main.post {

            callbacks.clear()
            waiting.clear()

            tts?.stop()
        }
    }

    // ---------- Initialize TTS ----------

    private fun startEngine(app: Context) {

        initializing = true

        tts = TextToSpeech(app) { status ->

            main.post {

                initializing = false

                val engine = tts

                val queued = ArrayList(waiting)
                waiting.clear()

                if (
                    status == TextToSpeech.SUCCESS &&
                    engine != null
                ) {

                    // Set initial default language.
                    engine.language = getLocale(
                        engine,
                        VaniLanguage.ENGLISH
                    )

                    engine.setOnUtteranceProgressListener(

                        object : UtteranceProgressListener() {

                            override fun onStart(
                                utteranceId: String?
                            ) {}

                            override fun onDone(
                                utteranceId: String?
                            ) {
                                finish(utteranceId)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(
                                utteranceId: String?
                            ) {
                                finish(utteranceId)
                            }

                            override fun onError(
                                utteranceId: String?,
                                errorCode: Int
                            ) {
                                Log.w(
                                    TAG,
                                    "TTS error: $errorCode"
                                )

                                finish(utteranceId)
                            }
                        }
                    )

                    ready = true

                    // Speak queued responses in order.
                    queued.forEach { item ->

                        say(
                            engine,
                            item.text,
                            item.language,
                            item.onDone
                        )
                    }

                } else {

                    Log.e(
                        TAG,
                        "TextToSpeech initialization failed"
                    )

                    // Continue silently if TTS is unavailable.
                    queued.forEach { item ->
                        item.onDone()
                    }
                }
            }
        }
    }

    // ---------- Select language ----------

    private fun getLocale(
        engine: TextToSpeech,
        language: VaniLanguage
    ): Locale {

        val desired = when (language) {

            VaniLanguage.ENGLISH ->
                Locale("en", "IN")

            VaniLanguage.HINDI ->
                Locale("hi", "IN")

            VaniLanguage.HINGLISH ->
                Locale("hi", "IN")
        }

        val availability =
            engine.isLanguageAvailable(desired)

        return if (
            availability >= TextToSpeech.LANG_AVAILABLE
        ) {

            desired

        } else {

            Log.w(
                TAG,
                "Requested TTS language unavailable: $desired"
            )

            val fallback = Locale("en", "IN")

            if (
                engine.isLanguageAvailable(fallback) >=
                TextToSpeech.LANG_AVAILABLE
            ) {
                fallback
            } else {
                Locale.getDefault()
            }
        }
    }

    // ---------- Speak response ----------

    private fun say(
        engine: TextToSpeech,
        text: String,
        language: VaniLanguage,
        onDone: () -> Unit
    ) {

        // Select voice language for this response.
        engine.language = getLocale(
            engine,
            language
        )

        val id = UUID.randomUUID().toString()

        callbacks[id] = onDone

        val result = engine.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            id
        )

        if (result != TextToSpeech.SUCCESS) {

            Log.e(
                TAG,
                "Could not speak response"
            )

            callbacks.remove(id)?.let { callback ->
                main.post {
                    callback()
                }
            }
        }
    }

    // ---------- Speech completion ----------

    private fun finish(utteranceId: String?) {

        val callback = utteranceId?.let {
            callbacks.remove(it)
        } ?: return

        main.post {
            callback()
        }
    }
}
