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

enum class RecognitionMode {
    SYSTEM_DEFAULT,
    ON_DEVICE
}

enum class RecognitionFailure {
    PERMISSION_REQUIRED,
    RECOGNIZER_UNAVAILABLE,
    ON_DEVICE_UNAVAILABLE,
    AUDIO,
    NETWORK,
    NETWORK_TIMEOUT,
    SERVER,
    SPEECH_TIMEOUT,
    NO_MATCH,
    BUSY,
    CLIENT,
    EMPTY_RESULT,
    START_FAILED,
    UNKNOWN
}

sealed interface RecognitionStartResult {
    data object Started : RecognitionStartResult
    data object AlreadyListening : RecognitionStartResult
    data object PermissionRequired : RecognitionStartResult
    data object RecognizerUnavailable : RecognitionStartResult
    data object OnDeviceUnavailable : RecognitionStartResult
    data object StartFailed : RecognitionStartResult
}

/**
 * One-shot speech-to-text adapter. It does not implement continuous wake-word
 * detection; callers explicitly start and stop each recognition session.
 *
 * All methods must be called on Android's main thread, as required by
 * SpeechRecognizer. ON_DEVICE never silently falls back to network recognition.
 */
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
    private var speechRecognizer: SpeechRecognizer? = null
    private var listening = false

    fun start(
        language: AssistantLanguage,
        mode: RecognitionMode = RecognitionMode.SYSTEM_DEFAULT
    ): RecognitionStartResult {
        if (listening) return RecognitionStartResult.AlreadyListening

        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return RecognitionStartResult.PermissionRequired
        }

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
                    ) {
                        return RecognitionStartResult.OnDeviceUnavailable
                    }
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                }
            }
        } catch (_: RuntimeException) {
            return RecognitionStartResult.StartFailed
        }

        speechRecognizer?.destroy()
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(createRecognitionListener())

        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        return try {
            recognizer.startListening(request)
            listening = true
            RecognitionStartResult.Started
        } catch (_: RuntimeException) {
            listening = false
            recognizer.destroy()
            speechRecognizer = null
            RecognitionStartResult.StartFailed
        }
    }

    fun stopListening() {
        if (listening) speechRecognizer?.stopListening()
    }

    fun cancel() {
        if (listening) speechRecognizer?.cancel()
        listening = false
    }

    fun release() {
        listening = false
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            listening = false
            listener.onFailure(mapFailure(error))
        }

        override fun onResults(results: Bundle?) {
            listening = false
            val candidates = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.filter { it.isNotBlank() }
                .orEmpty()
            if (candidates.isEmpty()) {
                listener.onFailure(RecognitionFailure.EMPTY_RESULT)
            } else {
                listener.onFinalResults(candidates)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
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
