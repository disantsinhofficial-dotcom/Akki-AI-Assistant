package com.akki.aiassistant.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.akki.aiassistant.MainActivity

/**
 * User-started, one-shot speech recognition foreground service.
 *
 * This connects the recognizer to the command classifier but deliberately
 * does not execute classified commands or implement acoustic wake-word loops.
 */
class WakeListeningService : Service() {
    private var recognitionClient: AndroidSpeechRecognitionClient? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || intent == null) {
            stopRecognition()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildNotification("Preparing voice recognition…"))
        startRecognition(intent)
        // A microphone session must never be resurrected without a fresh user action.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopRecognition()
        super.onDestroy()
    }

    private fun startRecognition(intent: Intent) {
        stopRecognition()
        val language = when (intent.getStringExtra(EXTRA_LANGUAGE)) {
            AssistantLanguage.HINDI_INDIA.languageTag -> AssistantLanguage.HINDI_INDIA
            else -> AssistantLanguage.ENGLISH_INDIA
        }
        val mode = if (intent.getBooleanExtra(EXTRA_ON_DEVICE, false)) {
            RecognitionMode.ON_DEVICE
        } else {
            RecognitionMode.SYSTEM_DEFAULT
        }

        val coordinator = SpeechCommandCoordinator(callbacks = object : SpeechCommandCoordinator.Callbacks {
            override fun onPartialTranscript(text: String) {
                updateNotification("Heard: $text")
            }

            override fun onCommand(command: AssistantCommand) {
                updateNotification("Recognized: ${command.toDisplayText()}")
            }

            override fun onRecognitionFailure(failure: RecognitionFailure) {
                updateNotification("Recognition issue: ${failure.name.lowercase().replace('_', ' ')}")
            }
        })
        val client = AndroidSpeechRecognitionClient(this, coordinator)
        recognitionClient = client

        when (val result = client.start(language, mode)) {
            RecognitionStartResult.Started -> updateNotification("Listening · ${language.languageTag}")
            RecognitionStartResult.PermissionRequired -> updateNotification("Microphone permission required")
            RecognitionStartResult.RecognizerUnavailable -> updateNotification("Speech recognition unavailable")
            RecognitionStartResult.OnDeviceUnavailable -> updateNotification("Offline recognition unavailable on this device")
            RecognitionStartResult.AlreadyListening -> updateNotification("Recognition is already active")
            RecognitionStartResult.StartFailed -> updateNotification("Could not start speech recognition")
            RecognitionStartResult.Released -> updateNotification("Recognition session was closed")
        }
    }

    private fun stopRecognition() {
        recognitionClient?.release()
        recognitionClient = null
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Assistant listening",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows the current Akki AI Assistant voice session." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, WakeListeningService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Akki AI Assistant")
            .setContentText(message)
            .setContentIntent(openApp)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun AssistantCommand.toDisplayText(): String = when (this) {
        AssistantCommand.OpenSettings -> "Open settings"
        AssistantCommand.StopListening -> "Stop listening"
        AssistantCommand.Help -> "Help"
        is AssistantCommand.OpenApp -> "Open ${appName}"
        is AssistantCommand.AskAssistant -> "Question: ${question}"
        is AssistantCommand.Unknown -> if (utterance.isBlank()) "No command" else utterance
    }

    companion object {
        const val ACTION_STOP = "com.akki.aiassistant.voice.STOP"
        const val EXTRA_LANGUAGE = "com.akki.aiassistant.voice.LANGUAGE"
        const val EXTRA_ON_DEVICE = "com.akki.aiassistant.voice.ON_DEVICE"
        private const val CHANNEL_ID = "akki_assistant_listening"
        private const val NOTIFICATION_ID = 4101
    }
}
