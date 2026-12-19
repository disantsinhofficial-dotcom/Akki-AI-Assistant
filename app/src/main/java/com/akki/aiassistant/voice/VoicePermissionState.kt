package com.akki.aiassistant.voice

/**
 * Separates the mandatory microphone permission from the optional
 * notification-drawer visibility permission on Android 13+.
 */
data class VoicePermissionState(
    val microphoneGranted: Boolean,
    val notificationsGranted: Boolean
) {
    val canStartRecognition: Boolean
        get() = microphoneGranted

    val notificationWarning: Boolean
        get() = microphoneGranted && !notificationsGranted
}
