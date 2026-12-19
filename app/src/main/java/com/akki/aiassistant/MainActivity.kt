package com.akki.aiassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.akki.aiassistant.voice.AssistantLanguage
import com.akki.aiassistant.voice.VoicePermissionState
import com.akki.aiassistant.voice.WakeListeningService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AssistantHome(
                    onStart = { language, onDevice -> startListeningService(language, onDevice) },
                    onStop = { stopService(Intent(this, WakeListeningService::class.java)) },
                    hasAudioPermission = {
                        ContextCompat.checkSelfPermission(
                            this, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    },
                    hasNotificationPermission = {
                        Build.VERSION.SDK_INT < 33 ||
                            ContextCompat.checkSelfPermission(
                                this, Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                    },
                    onOpenAppSettings = {
                        val settingsIntent = Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        ).apply { data = android.net.Uri.parse("package:$packageName") }
                        startActivity(settingsIntent)
                    }
                )
            }
        }
    }

    private fun startListeningService(language: AssistantLanguage, onDevice: Boolean): Boolean {
        val intent = Intent(this, WakeListeningService::class.java).apply {
            putExtra(WakeListeningService.EXTRA_LANGUAGE, language.languageTag)
            putExtra(WakeListeningService.EXTRA_ON_DEVICE, onDevice)
        }
        return try {
            ContextCompat.startForegroundService(this, intent)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }
}

@Composable
private fun AssistantHome(
    onStart: (AssistantLanguage, Boolean) -> Boolean,
    onStop: () -> Unit,
    hasAudioPermission: () -> Boolean,
    hasNotificationPermission: () -> Boolean,
    onOpenAppSettings: () -> Unit
) {
    var status by remember { mutableStateOf("Setup required") }
    var selectedLanguage by remember { mutableStateOf(AssistantLanguage.ENGLISH_INDIA) }
    var onDeviceOnly by remember { mutableStateOf(false) }

    val permissionState = VoicePermissionState(
        microphoneGranted = hasAudioPermission(),
        notificationsGranted = hasNotificationPermission()
    )
    val permissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 && !hasNotificationPermission()) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun startWithCurrentPermissions(language: AssistantLanguage) {
        val state = VoicePermissionState(
            microphoneGranted = hasAudioPermission(),
            notificationsGranted = hasNotificationPermission()
        )
        if (!state.canStartRecognition) {
            status = "Microphone permission is required"
            return
        }
        status = if (onStart(language, onDeviceOnly)) {
            if (state.notificationWarning) {
                "Listening · notification permission denied; session notification may be hidden"
            } else {
                "Starting ${language.languageTag} recognition"
            }
        } else {
            "Could not start service. Check microphone and foreground-service permissions."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startWithCurrentPermissions(selectedLanguage)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Notification access is optional; denial must not block microphone recognition.
        status = if (hasNotificationPermission()) {
            "Notification permission granted"
        } else {
            "Notifications remain disabled; microphone recognition can still start"
        }
    }

    fun requestStart(language: AssistantLanguage) {
        selectedLanguage = language
        if (hasAudioPermission()) {
            startWithCurrentPermissions(language)
        } else {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Akki AI Assistant", style = MaterialTheme.typography.headlineMedium)
            Text("Independent Android voice assistant")
            Text("Voice session · $status")
            if (permissionState.notificationWarning) {
                Text(
                    "Notifications are disabled. Microphone access is still sufficient to start recognition.",
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            if (Build.VERSION.SDK_INT >= 33 && !permissionState.notificationsGranted) {
                Button(onClick = {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) {
                    Text("Enable optional notifications")
                }
            }
            if (!permissionState.microphoneGranted) {
                Button(onClick = onOpenAppSettings) {
                    Text("Open app settings for microphone access")
                }
            }
            Text("Recognition language")
            Button(onClick = { requestStart(AssistantLanguage.ENGLISH_INDIA) }) {
                Text("Start English (India)")
            }
            Button(onClick = { requestStart(AssistantLanguage.HINDI_INDIA) }) {
                Text("Start Hindi (India)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = onDeviceOnly, onCheckedChange = { onDeviceOnly = it })
                Text("On-device recognition only (no online fallback)")
            }
            Button(onClick = {
                onStop()
                status = "Listening service stopped"
            }) {
                Text("Stop listening")
            }
            Text(
                "Speech recognition is active only for a user-started session. " +
                    "Wake-word detection and automatic command execution are not available yet."
            )
        }
    }
}
