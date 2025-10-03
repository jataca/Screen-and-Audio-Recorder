package com.jataca.voicescreenrecorder.ui

import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

@Composable
fun AudioRecordingScreen(
    modifier: Modifier = Modifier,
    onStopRecording: (File?) -> Unit
) {
    val context = LocalContext.current
    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var elapsedSeconds by remember { mutableStateOf(0) }

    // Timer: runs only while recording and not paused
    LaunchedEffect(isRecording, isPaused) {
        if (isRecording && !isPaused) {
            while (isRecording && !isPaused) {
                delay(1000L)
                elapsedSeconds += 1
            }
        }
    }

    fun startRecording() {
        try {
            outputFile = File(context.cacheDir, "temp_recording_${System.currentTimeMillis()}.3gp")
            mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setOutputFile(outputFile!!.absolutePath)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                prepare()
                start()
            }
            elapsedSeconds = 0
            isRecording = true
            isPaused = false
        } catch (e: IOException) {
            e.printStackTrace()
            mediaRecorder?.release()
            mediaRecorder = null
            outputFile = null
            isRecording = false
            isPaused = false
        }
    }

    fun stopRecording() {
        try {
            // Some devices are safer resuming before stop if paused
            if (isPaused && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try { mediaRecorder?.resume() } catch (_: Exception) {}
            }
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {}
        mediaRecorder = null
        isRecording = false
        isPaused = false
        onStopRecording(outputFile)
    }

    fun pauseRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mediaRecorder?.pause()
                isPaused = true
            } catch (_: Exception) {}
        }
    }

    fun resumeRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                mediaRecorder?.resume()
                isPaused = false
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = when {
                !isRecording -> "Ready to Record"
                isPaused -> "Paused"
                else -> "Recording..."
            },
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        if (isRecording) {
            Text(
                text = String.format("%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        // Start / Stop
        FloatingActionButton(
            onClick = {
                if (isRecording) stopRecording() else startRecording()
            },
            containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(100.dp)
                .padding(bottom = if (isRecording) 16.dp else 0.dp)
        ) {
            Icon(
                imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isRecording) "Stop Recording" else "Start Recording",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }

        // Pause / Resume (visible while recording)
        if (isRecording) {
            OutlinedButton(
                onClick = { if (isPaused) resumeRecording() else pauseRecording() },
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N,
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(48.dp)
            ) {
                Text(if (isPaused) "Resume" else "Pause")
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                Text(
                    text = "Pause not supported on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }


//            Text(
//                text = if (isPaused) "Tap Resume to continue" else "Tap Stop to finish",
//                style = MaterialTheme.typography.bodyMedium,
//                modifier = Modifier.padding(top = 16.dp)
//            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaRecorder?.release()
            mediaRecorder = null
        }
    }
}
