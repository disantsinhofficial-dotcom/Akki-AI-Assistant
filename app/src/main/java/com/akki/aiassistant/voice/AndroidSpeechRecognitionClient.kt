package com.akki.aiassistant.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat

enum class AssistantLanguage(val languageTag: String) {
    ENGLISH_INDIA("en-IN"),
    HINDI_INDIA("hi-IN")
}

enum class RecognitionMode { SYSTEM_DEFAULT, ON_DEVICE }

enum class RecognitionFailure {
    PERMISSION_REQUIRED, RECOGNIZER_UNAVAILABLE, ON_DEVICE_UNAVAILABLE,
    AUDIO, NETWORK, NETWORK_TIMEOUT, SERVER, SPEECH_TIMEOUT, NO_MATCH,
    BUSY, CLIENT, EMPTY_RESULT, START_FAILED, UNKNOWN
}

sealed interface RecognitionStartResult {
    data object Started : RecognitionStartResult
    data object AlreadyListening : RecognitionStartResult
    data object PermissionRequired : RecognitionStartResult
    data object RecognizerUnavailable : RecognitionStartResult
    data object OnDeviceUnavailable : RecognitionStartResult
    data object StartFailed : RecognitionStartResult
    data object Released : RecognitionStartResult
}

/** One-shot recognizer adapter. All public methods must run on Android's main thread. */
class AndroidSpeechRecognitionClient(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onPartialResult(text: String)
        fun onFinalResults(candidates: List<String>)
        fun onFailure(failure: RecognitionFailure)
    }

    private val appContext = context.applicationContext
    private val session = RecognitionSessionGuard()
    private var speechRecognizer: SpeechRecognizer? = null

    fun start(
        language: AssistantLanguage,
        mode: RecognitionMode = RecognitionMode.SYSTEM_DEFAULT
    ): RecognitionStartResult {
        if (session.isReleased) return RecognitionStartResult.Released
        if (!session.isIdle) return RecognitionStartResult.AlreadyListening
        if (ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) return RecognitionStartResult.PermissionRequired
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            return RecognitionStartResult.RecognizerUnavailable
        }

        val recognizer = try {
            when (mode) {
                RecognitionMode.SYSTEM_DEFAULT ->
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                RecognitionMode.ON_DEVICE -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        !SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
                    ) return RecognitionStartResult.OnDeviceUnavailable
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                }
            }
        } catch (_: RuntimeException) {
            return RecognitionStartResult.StartFailed
        }

        val token = session.begin() ?: run {
            recognizer.destroy()
            return if (session.isReleased) RecognitionStartResult.Released
            else RecognitionStartResult.AlreadyListening
        }

        return try {
            speechRecognizer?.destroy()
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(createRecognitionListener(token))
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(request)
            RecognitionStartResult.Started
        } catch (_: RuntimeException) {
            session.finish(token)
            if (speechRecognizer === recognizer) speechRecognizer = null
            runCatching { recognizer.destroy() }
            RecognitionStartResult.StartFailed
        }
    }

    fun stopListening() {
        if (session.markStopping()) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: RuntimeException) {
                session.cancel()
                destroyRecognizer()
                listener.onFailure(RecognitionFailure.START_FAILED)
            }
        }
    }

    fun cancel() {
        if (session.cancel()) {
            val recognizer = speechRecognizer
            speechRecognizer = null
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
        }
    }

    /** Terminal cleanup. A released client cannot be started again. */
    fun release() {
        session.release()
        destroyRecognizer()
    }

    private fun destroyRecognizer() {
        val recognizer = speechRecognizer
        speechRecognizer = null
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
    }

    private fun createRecognitionListener(token: Long) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            if (!session.finish(token)) return
            listener.onFailure(mapFailure(error))
        }

        override fun onResults(results: Bundle?) {
            if (!session.finish(token)) return
            val candidates = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (candidates.isEmpty()) listener.onFailure(RecognitionFailure.EMPTY_RESULT)
            else listener.onFinalResults(candidates)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!session.isCurrent(token)) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
            if (text != null) listener.onPartialResult(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun mapFailure(error: Int): RecognitionFailure = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> RecognitionFailure.AUDIO
        SpeechRecognizer.ERROR_NETWORK -> RecognitionFailure.NETWORK
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> RecognitionFailure.NETWORK_TIMEOUT
        SpeechRecognizer.ERROR_SERVER -> RecognitionFailure.SERVER
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> RecognitionFailure.SPEECH_TIMEOUT
        SpeechRecognizer.ERROR_NO_MATCH -> RecognitionFailure.NO_MATCH
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> RecognitionFailure.BUSY
        SpeechRecognizer.ERROR_CLIENT -> RecognitionFailure.CLIENT
        else -> RecognitionFailure.UNKNOWN
    }
}
