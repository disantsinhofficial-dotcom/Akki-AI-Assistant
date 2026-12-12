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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.akki.aiassistant.voice.WakeListeningService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AssistantHome(
                    onStart = { startListeningService() },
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

    private fun startListeningService() {
        val intent = Intent(this, WakeListeningService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }
}

@Composable
private fun AssistantHome(
    onStart: () -> Unit,
    onStop: () -> Unit,
    hasAudioPermission: () -> Boolean
) {
    var status by remember { mutableStateOf("Setup required") }
    val permissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission()
        if (audioGranted) {
            onStart()
            status = "Listening service started"
        } else {
            status = "Microphone permission is required"
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Akki AI Assistant", style = MaterialTheme.typography.headlineMedium)
            Text("Independent Android voice assistant")
            Text("Foundation stage · $status")
            Button(onClick = { permissionLauncher.launch(permissions.toTypedArray()) }) {
                Text("Enable listening service")
            }
            Button(onClick = {
                onStop()
                status = "Listening service stopped"
            }) {
                Text("Stop listening service")
            }
            Text(
                "This build verifies the permission and foreground-service foundation. " +
                    "Wake-word detection and speech commands are not active yet."
            )
        }
    }
}
