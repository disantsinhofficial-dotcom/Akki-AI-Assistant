package com.akki.aiassistant.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePermissionStateTest {
    @Test fun microphonePermissionIsRequiredToStart() {
        val state = VoicePermissionState(
            microphoneGranted = false,
            notificationsGranted = true
        )
        assertFalse(state.canStartRecognition)
        assertFalse(state.notificationWarning)
    }

    @Test fun grantedMicrophoneAllowsStartWhenNotificationsAreDenied() {
        val state = VoicePermissionState(
            microphoneGranted = true,
            notificationsGranted = false
        )
        assertTrue(state.canStartRecognition)
        assertTrue(state.notificationWarning)
    }

    @Test fun bothPermissionsGrantedHasNoWarning() {
        val state = VoicePermissionState(
            microphoneGranted = true,
            notificationsGranted = true
        )
        assertTrue(state.canStartRecognition)
        assertFalse(state.notificationWarning)
    }
}
