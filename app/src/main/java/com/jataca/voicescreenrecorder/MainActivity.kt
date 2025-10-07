package com.jataca.voicescreenrecorder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.jataca.voicescreenrecorder.ui.AudioRecordingScreen
import com.jataca.voicescreenrecorder.ui.RecorderScreen
import com.jataca.voicescreenrecorder.ui.RecordingActionsScreen
import com.jataca.voicescreenrecorder.ui.theme.VoiceScreenRecorderTheme
import java.io.File
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.jataca.voicescreenrecorder.ui.ScreenAudioSource
import com.jataca.voicescreenrecorder.ui.ScreenRecordingOptionsScreen
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private var hasPermissions by mutableStateOf(false)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermissions = permissions.values.all { it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hasPermissions = checkPermissions()
        enableEdgeToEdge()
        showMain()
    }

    private fun showMain() {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    RecorderScreen(
                        modifier = Modifier.padding(innerPadding),
                        hasPermissions = hasPermissions,
                        onRequestPermissions = { requestPermissions() },
                        onAudioRecordingClick = { navigateToAudioRecording() },
                        onScreenRecordingClick = { navigateToScreenRecording() }
                    )
                }
            }
        }
    }

    private fun checkPermissions(): Boolean {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        return permissions.all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermissions() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        requestPermissionLauncher.launch(permissions)
    }

    private fun navigateToAudioRecording() {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AudioRecordingScreen(
                        modifier = Modifier.padding(innerPadding),
                        onStopRecording = { file ->
                            navigateToRecordingActions(file)
                        }
                    )
                }
            }
        }
    }

    private fun navigateToRecordingActions(recordingFile: File?) {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    RecordingActionsScreen(
                        recordingFile = recordingFile,
                        modifier = Modifier.padding(innerPadding),
                        onSave = { file ->
                            val success = saveRecordingFile(this@MainActivity, file)
                            if (success) showSaveSuccessAndReturn() else showSaveErrorAndReturn()
                        },
                        onDelete = { recreateMainScreen() },
                        onBack = { recreateMainScreen() }
                    )
                }
            }
        }
    }

    private fun navigateToScreenRecording() {
        // Intermediate options screen
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ScreenRecordingOptionsScreen(
                        modifier = Modifier.padding(innerPadding),
                        onBack = { recreateMainScreen() },
                        onStart = { audioSource ->
                            // Placeholder: proceed to actual screen recording flow
                            startScreenRecordingFlow(audioSource)
                        }
                    )
                }
            }
        }
    }

    private fun startScreenRecordingFlow(audioSource: ScreenAudioSource) {
        // Placeholder UI until implementation of MediaProjection + recording service
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Surface(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                    ) {
                        Text(
                            text = "Starting screen recording with audio: $audioSource\n(TODO: Implement MediaProjection flow)",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
        }
        // Future steps:
        // 1. Request MediaProjection via startActivityForResult(MediaProjectionManager.createScreenCaptureIntent()).
        // 2. Configure audio: NONE -> no audio; MICROPHONE -> include mic via AudioRecord; INTERNAL -> AudioPlaybackCaptureConfig (API 29+).
        // 3. Use MediaCodec + VirtualDisplay or MediaRecorder for combined capture.
    }

    private fun recreateMainScreen() = showMain()

    private fun saveRecordingFile(context: Context, tempFile: File): Boolean {
        return try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "VoiceRecording_$timestamp.3gp"

            // For Android 10+ (API 29+), use MediaStore
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/3gpp")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/VoiceScreenRecorder")
                }

                val uri = contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, contentValues)
                uri?.let {
                    contentResolver.openOutputStream(it)?.use { outputStream ->
                        FileInputStream(tempFile).use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                }
            } else {
                // For older versions, save to external storage
                val musicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "VoiceScreenRecorder")
                if (!musicDir.exists()) {
                    musicDir.mkdirs()
                }

                val savedFile = File(musicDir, fileName)
                FileInputStream(tempFile).use { input ->
                    FileOutputStream(savedFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }

            // Delete the temporary file after successful save
            tempFile.delete()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    private fun showSaveSuccessAndReturn() {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = remember { SnackbarHostState() }.apply {
                                LaunchedEffect(Unit) {
                                    showSnackbar("Recording saved successfully!")
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    RecorderScreen(
                        modifier = Modifier.padding(innerPadding),
                        hasPermissions = hasPermissions,
                        onRequestPermissions = { requestPermissions() },
                        onAudioRecordingClick = { navigateToAudioRecording() },
                        onScreenRecordingClick = { navigateToScreenRecording() }
                    )
                }
            }
        }
    }

    private fun showSaveErrorAndReturn() {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = remember { SnackbarHostState() }.apply {
                                LaunchedEffect(Unit) {
                                    showSnackbar("Failed to save recording")
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    RecorderScreen(
                        modifier = Modifier.padding(innerPadding),
                        hasPermissions = hasPermissions,
                        onRequestPermissions = { requestPermissions() },
                        onAudioRecordingClick = { navigateToAudioRecording() },
                        onScreenRecordingClick = { navigateToScreenRecording() }
                    )
                }
            }
        }
    }

}
