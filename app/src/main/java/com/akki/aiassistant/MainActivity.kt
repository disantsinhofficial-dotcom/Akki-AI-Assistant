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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.akki.aiassistant.voice.AssistantLanguage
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
    hasAudioPermission: () -> Boolean
) {
    var status by remember { mutableStateOf("Setup required") }
    var selectedLanguage by remember { mutableStateOf(AssistantLanguage.ENGLISH_INDIA) }
    var onDeviceOnly by remember { mutableStateOf(false) }

    val permissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission()
        if (audioGranted) {
            status = if (onStart(selectedLanguage, onDeviceOnly)) {
                "Starting ${selectedLanguage.languageTag} recognition"
            } else {
                "Could not start service. Check microphone and foreground-service permissions."
            }
        } else {
            status = "Microphone permission is required"
        }
    }

    fun requestStart(language: AssistantLanguage) {
        selectedLanguage = language
        if (hasAudioPermission()) {
            status = if (onStart(language, onDeviceOnly)) {
                "Starting ${language.languageTag} recognition"
            } else {
                "Could not start service. Check microphone and foreground-service permissions."
            }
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
            Text("Recognition language")
            Button(onClick = { requestStart(AssistantLanguage.ENGLISH_INDIA) }) {
                Text("Start English (India)")
            }
            Button(onClick = { requestStart(AssistantLanguage.HINDI_INDIA) }) {
                Text("Start Hindi (India)")
            }
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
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
