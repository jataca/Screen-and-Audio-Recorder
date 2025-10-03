package com.jataca.voicescreenrecorder.ui

import android.media.MediaPlayer
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun RecordingActionsScreen(
    recordingFile: File?,
    modifier: Modifier = Modifier,
    onSave: (File) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    fun startPlayback(file: File) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            start()
            setOnCompletionListener {
                isPlaying = false
                isPaused = false
                release()
                mediaPlayer = null
            }
        }
        isPlaying = true
        isPaused = false
    }

    fun pausePlayback() {
        if (!isPaused) {
            mediaPlayer?.pause()
            isPaused = true
        }
    }

    fun resumePlayback() {
        if (isPaused) {
            mediaPlayer?.start()
            isPaused = false
        }
    }

    fun stopPlayback() {
        mediaPlayer?.apply {
            try { stop() } catch (_: Exception) {}
            release()
        }
        mediaPlayer = null
        isPlaying = false
        isPaused = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (recordingFile == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Recording failed",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(bottom = 24.dp)
                )
                Button(onClick = onBack) { Text("Back") }
            }
            return@Box
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .wrapContentHeight()
        ) {
            Text(
                text = "Recording Complete",
                style = MaterialTheme.typography.headlineMedium
            )

            FloatingActionButton(
                onClick = {
                    if (!isPlaying) startPlayback(recordingFile) else stopPlayback()
                },
                containerColor = if (isPlaying) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(90.dp)
            ) {
                val icon = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow
                val desc = if (isPlaying) "Stop" else "Play"
                Icon(icon, contentDescription = desc, modifier = Modifier.size(42.dp))
            }

            if (isPlaying) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (isPaused) resumePlayback() else pausePlayback() },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 170.dp, minHeight = 48.dp)
                    ) {
                        val icon = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause
                        val label = if (isPaused) "Resume" else "Pause"
                        Icon(icon, contentDescription = label, modifier = Modifier.padding(end = 6.dp))
                        Text(label)
                    }
//                    Text(
//                        text = if (isPaused) "Tap Resume to continue" else "Tap Stop to finish",
//                        style = MaterialTheme.typography.bodyMedium
//                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (isPlaying) stopPlayback()
                        onSave(recordingFile)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Save")
                }
                Button(
                    onClick = {
                        if (isPlaying) stopPlayback()
                        recordingFile.delete()
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Delete")
                }
            }
        }
    }
}
