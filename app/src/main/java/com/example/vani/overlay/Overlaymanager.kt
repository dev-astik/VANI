package com.example.vani.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.vani.commands.CommandProcessor
import com.example.vani.commands.CommandResult
import com.example.vani.recent.RecentCommandStore
import com.example.vani.commands.PendingAction
import com.example.vani.commands.ReplyOption
import com.example.vani.commands.Speaker
import com.example.vani.theme.ThemePrefs
import com.example.vani.theme.VaniTheme
import com.example.vani.commands.VaniLanguage

object OverlayManager {

    private const val TAG = "VaniOverlay"

    private val handler = Handler(Looper.getMainLooper())

    // Separate coroutine scope for AI responses.

    var onDismissed: (() -> Unit)? = null

    val isShowing: Boolean
        get() = composeView != null

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var appContext: Context? = null

    @SuppressLint("StaticFieldLeak")
    private var voiceListener: VoiceListener? = null

    private var uiState by mutableStateOf(ListeningUiState())

    // Identifies the current overlay interaction.
    private var session = 0

    // Ignores callbacks from old voice listeners.
    private var listenerGeneration = 0

    // Stores a question waiting for the user's answer.
    private var question: CommandResult? = null
    private var questionRetries = 0

    @RequiresApi(Build.VERSION_CODES.M)
    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    @RequiresApi(Build.VERSION_CODES.M)
    fun show(context: Context) {

        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post {
                show(context.applicationContext)
            }
            return
        }

        // If already visible, start listening again.
        if (composeView != null) {
            startListening()
            return
        }

        val app = context.applicationContext

        if (!canDrawOverlays(app)) {
            Log.w(TAG, "Overlay permission has not been granted")
            return
        }

        val wm = app.getSystemService(
            Context.WINDOW_SERVICE
        ) as WindowManager

        val owner = OverlayLifecycleOwner()
        owner.start()

        val view = ComposeView(app).apply {

            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)

            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindow
            )

            setContent {
                // Same theme as the app (moon/sun button), phone theme as fallback
                val systemDark = isSystemInDarkTheme()
                val dark = remember { ThemePrefs.load(app) ?: systemDark }

                VaniTheme(
                    darkTheme = dark
                ) {
                    ListeningOverlay(
                        state = uiState,

                        onClose = {
                            hide()
                        },

                        onRetry = {
                            startListening()
                        },

                        onOption = { option ->
                            submitOption(option)
                        }
                    )
                }
            }
        }

        try {
            wm.addView(view, layoutParams())
        } catch (error: Exception) {
            Log.e(TAG, "Could not add the overlay window", error)
            owner.destroy()
            return
        }

        windowManager = wm
        composeView = view
        lifecycleOwner = owner
        appContext = app

        voiceListener = createListener(app)

        // Show greeting UI and speak before listening.
        speakGreeting()
    }

    // ---------- Initial greeting ----------

    private fun speakGreeting() {

        val context = appContext ?: return

        if (composeView == null) return

        val mySession = session

        uiState = ListeningUiState(
            phase = ListeningPhase.Greeting,
            message = "Yes, how can I help you?"
        )

        Log.d(TAG, "Speaking initial greeting")

        Speaker.speak(
            context,
            "Yes, how can I help you?",
            language = VaniLanguage.ENGLISH,
            onDone = {
                if (composeView != null && mySession == session) {
                    startListening()
                }
            }
        )
    }

    // ---------- Hide overlay ----------

    fun hide() {

        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post {
                hide()
            }
            return
        }

        val wasShowing = composeView != null

        // Invalidate old callbacks.
        session++
        listenerGeneration++

        // Cancel pending callbacks.
        handler.removeCallbacksAndMessages(null)

        Speaker.stop()

        voiceListener?.stop()
        voiceListener = null

        question = null
        questionRetries = 0

        PendingAction.clear()

        val view = composeView
        val wm = windowManager
        val owner = lifecycleOwner

        composeView = null
        windowManager = null
        lifecycleOwner = null
        appContext = null

        if (view != null && wm != null) {
            try {
                wm.removeView(view)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Overlay was already removed", error)
            } catch (error: Exception) {
                Log.e(TAG, "Could not remove the overlay", error)
            }
        }

        owner?.destroy()

        uiState = ListeningUiState()

        if (wasShowing) {
            onDismissed?.invoke()
        }
    }

    // ---------- Voice listener ----------

    private fun createListener(context: Context): VoiceListener {

        val generation = ++listenerGeneration

        return VoiceListener(
            context = context,

            onPartial = { text ->
                handler.post {
                    if (
                        composeView != null &&
                        generation == listenerGeneration
                    ) {
                        uiState = uiState.copy(
                            phase = ListeningPhase.Listening,
                            transcript = text
                        )
                    }
                }
            },

            onFinal = { text ->
                handler.post {
                    if (
                        composeView != null &&
                        generation == listenerGeneration
                    ) {
                        // Stop speech recognition before processing the message.
                        voiceListener?.stop()

                        handleFinal(context, text)
                    }
                }
            },

            onFailure = {
                handler.post {
                    if (
                        composeView != null &&
                        generation == listenerGeneration
                    ) {
                        onNoSpeech()
                    }
                }
            }
        )
    }

    // ---------- Start listening ----------

    private fun startListening() {

        handler.removeCallbacksAndMessages(null)

        if (composeView == null || voiceListener == null) {
            return
        }

        question = null
        questionRetries = 0

        uiState = ListeningUiState(
            phase = ListeningPhase.Listening
        )

        beginRecognition()
    }

    // ---------- Listen for an answer ----------

    private fun listenForAnswer(asked: CommandResult) {

        if (composeView == null || voiceListener == null) {
            return
        }

        question = asked

        uiState = ListeningUiState(
            phase = ListeningPhase.Listening,
            prompt = asked.message,
            options = asked.options
        )

        beginRecognition()
    }

    private fun beginRecognition() {

        try {
            voiceListener?.start()
        } catch (error: Exception) {
            Log.e(TAG, "Could not start voice recognition", error)
            fail()
        }
    }

    // ---------- Handle recognized command ----------

    private fun handleFinal(
        context: Context,
        text: String
    ) {

        if (text.isBlank()) {
            onNoSpeech()
            return
        }

        uiState = ListeningUiState(
            phase = ListeningPhase.Processing,
            transcript = text
        )

        val mySession = session

        handler.postDelayed({

            if (composeView == null || mySession != session) {
                return@postDelayed
            }

            CommandProcessor.handleAsync(context, text) { result ->

                handler.post {

                    if (
                        composeView == null ||
                        mySession != session
                    ) {
                        return@post
                    }

                    handleCommandResult(
                        context,
                        text,
                        result,
                        mySession
                    )
                }
            }

        }, 300L)
    }

    // ---------- Route command result to existing system or AI ----------


    private fun handleCommandResult(
        context: Context,
        text: String,
        result: CommandResult,
        mySession: Int
    ) {

        if (composeView == null || mySession != session) {
            return
        }

        Log.d(
            TAG,
            "Command processing completed: ${result.message}"
        )

        // Save what the user said so Home > Recent Commands shows it
        RecentCommandStore.add(context, text)

        // Display and speak the result directly.
        showResult(
            context,
            text,
            result,
            mySession
        )
    }


    // ---------- Handle screen option selection ----------

    private fun submitOption(option: ReplyOption) {

        val context = appContext ?: return

        if (composeView == null) {
            return
        }

        session++

        handler.removeCallbacksAndMessages(null)

        Speaker.stop()

        voiceListener?.stop()

        voiceListener = createListener(context)

        handleFinal(
            context,
            option.command
        )
    }

    // ---------- Show command result ----------

    private fun showResult(
        context: Context,
        text: String,
        result: CommandResult,
        mySession: Int
    ) {

        if (composeView == null || mySession != session) {
            return
        }

        // If VANI needs an answer, speak the question first.
        if (result.needsReply) {

            question = result
            questionRetries = 0

            uiState = ListeningUiState(
                phase = ListeningPhase.Asking,
                prompt = result.message,
                options = result.options
            )

            speakThen(
                context,
                result.message,
                mySession
            ) {

                handler.postDelayed({

                    if (
                        composeView != null &&
                        mySession == session &&
                        question === result
                    ) {
                        listenForAnswer(result)
                    }

                }, 250L)
            }

            return
        }

        question = null

        uiState = ListeningUiState(
            phase = if (result.success) {
                ListeningPhase.Success
            } else {
                ListeningPhase.Error
            },
            transcript = text,
            message = result.message
        )

        // Speak the result before closing the overlay.
        speakThen(
            context,
            result.message,
            mySession
        ) {

            handler.postDelayed(
                { hide() },
                if (result.success) 1200L else 2500L
            )
        }
    }

    // ---------- Text-to-Speech helper ----------

    private fun speakThen(
        context: Context,
        message: String,
        mySession: Int,
        language: VaniLanguage = VaniLanguage.ENGLISH,
        then: () -> Unit
    ) {
        Speaker.speak(
            context,
            message,
            language = language,
            onDone = {
                if (composeView != null && mySession == session) {
                    then()
                }
            }
        )
    }


    // ---------- Handle no speech ----------

    private fun onNoSpeech() {

        if (composeView == null) {
            return
        }

        val asked = question

        if (asked == null) {
            fail()
            return
        }

        // Retry once when waiting for an answer.
        if (questionRetries < 1) {

            questionRetries++

            val mySession = session

            handler.postDelayed({

                if (
                    composeView != null &&
                    mySession == session &&
                    question === asked
                ) {
                    listenForAnswer(asked)
                }

            }, 400L)

            return
        }

        question = null

        PendingAction.clear()

        val message = "I didn't hear an answer, so I cancelled that."

        uiState = ListeningUiState(
            phase = ListeningPhase.Error,
            message = message
        )

        val context = appContext
        val mySession = session

        if (context != null) {

            speakThen(
                context,
                message,
                mySession
            ) {
                handler.postDelayed(
                    { hide() },
                    1500L
                )
            }

        } else {

            handler.postDelayed(
                { hide() },
                3000L
            )
        }
    }

    // ---------- General failure ----------

    private fun fail() {

        if (composeView == null) {
            return
        }

        uiState = ListeningUiState(
            phase = ListeningPhase.Error,
            message = "Sorry, I couldn't hear you clearly. Please try again."
        )

        handler.postDelayed(
            { hide() },
            4000L
        )
    }

    // ---------- Window layout ----------

    private fun layoutParams(): WindowManager.LayoutParams {

        val type = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        ) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    // Overlay windows are NOT GPU-drawn by default; this makes the
                    // waves, glow and shadows render on the GPU (main lag fix)
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
    }
}

// ---------- Overlay lifecycle owner ----------

private class OverlayLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)

    private val savedStateController =
        SavedStateRegistryController.create(this)

    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    init {

        savedStateController.performAttach()
        savedStateController.performRestore(null)

        lifecycleRegistry.handleLifecycleEvent(
            Lifecycle.Event.ON_CREATE
        )
    }

    fun start() {

        lifecycleRegistry.handleLifecycleEvent(
            Lifecycle.Event.ON_START
        )

        lifecycleRegistry.handleLifecycleEvent(
            Lifecycle.Event.ON_RESUME
        )
    }

    fun destroy() {

        if (
            lifecycleRegistry.currentState.isAtLeast(
                Lifecycle.State.RESUMED
            )
        ) {
            lifecycleRegistry.handleLifecycleEvent(
                Lifecycle.Event.ON_PAUSE
            )
        }

        if (
            lifecycleRegistry.currentState.isAtLeast(
                Lifecycle.State.STARTED
            )
        ) {
            lifecycleRegistry.handleLifecycleEvent(
                Lifecycle.Event.ON_STOP
            )
        }

        if (
            lifecycleRegistry.currentState !=
            Lifecycle.State.DESTROYED
        ) {
            lifecycleRegistry.handleLifecycleEvent(
                Lifecycle.Event.ON_DESTROY
            )
        }

        store.clear()
    }
}