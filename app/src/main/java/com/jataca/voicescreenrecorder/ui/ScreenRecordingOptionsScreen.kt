package com.jataca.voicescreenrecorder.ui

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class ScreenAudioSource {
    NONE, MICROPHONE, INTERNAL
}

@Composable
fun ScreenRecordingOptionsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onStart: (ScreenAudioSource) -> Unit
) {
    var selection by remember { mutableStateOf<ScreenAudioSource?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Screen Recording Audio",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(bottom = 40.dp)
        ) {
            AudioOptionRow(
                title = "Microphone",
                desc = "Capture mic input (your voice).",
                selected = selection == ScreenAudioSource.MICROPHONE
            ) { selection = ScreenAudioSource.MICROPHONE }

            AudioOptionRow(
                title = "Internal Audio",
                desc = if (Build.VERSION.SDK_INT >= 29)
                    "Capture app/system playback (API 29+)."
                else
                    "Requires Android 10+ (not available).",
                enabled = Build.VERSION.SDK_INT >= 29,
                selected = selection == ScreenAudioSource.INTERNAL
            ) { if (Build.VERSION.SDK_INT >= 29) selection = ScreenAudioSource.INTERNAL }

            AudioOptionRow(
                title = "No Audio",
                desc = "Record only the screen visuals.",
                selected = selection == ScreenAudioSource.NONE
            ) { selection = ScreenAudioSource.NONE }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f)
            ) { Text("Back") }

            Button(
                onClick = { selection?.let(onStart) },
                enabled = selection != null,
                modifier = Modifier.weight(1f)
            ) { Text("Start") }
        }
    }
}

@Composable
private fun AudioOptionRow(
    title: String,
    desc: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.fillMaxWidth(0.9f)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    }
}
