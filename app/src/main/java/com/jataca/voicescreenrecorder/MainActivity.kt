package com.jataca.voicescreenrecorder

import android.Manifest
import android.app.ActivityManager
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.jataca.voicescreenrecorder.ui.ScreenAudioSource
import com.jataca.voicescreenrecorder.ui.ScreenRecordingOptionsScreen
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import android.media.projection.MediaProjectionManager
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import com.jataca.voicescreenrecorder.screen.ScreenRecordingService
import android.util.Log
import android.widget.Toast
import com.jataca.voicescreenrecorder.ui.ScreenRecordingResultBus
import com.jataca.voicescreenrecorder.ui.ScreenRecordingReviewScreen

class MainActivity : ComponentActivity() {
    private var hasPermissions by mutableStateOf(false)
    private var selectedAudioSource: ScreenAudioSource = ScreenAudioSource.NONE

    // Move this to class level - register before onCreate
    private val screenCaptureLauncher = registerForActivityResult(
        StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            Log.d("MainActivity", "Screen capture permission granted")
            ScreenRecordingService.start(
                this,
                result.resultCode,
                result.data!!,
                selectedAudioSource
            )
            Toast.makeText(this, "Screen recording started", Toast.LENGTH_SHORT).show()
            showMain()
        } else {
            Log.d("MainActivity", "Screen capture permission denied")
            Toast.makeText(this, "Screen recording cancelled", Toast.LENGTH_SHORT).show()
            showMain()
        }
    }
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermissions = permissions.values.all { it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hasPermissions = checkPermissions()
        enableEdgeToEdge()

        // Add this line to observe screen recording results
        observeScreenRecordingResults()

        showMain()
    }

    override fun onResume() {
        super.onResume()
        hasPermissions = checkPermissions()

        if (isServiceRunning()) {
            Toast.makeText(this, "Screen recording active - check notification panel", Toast.LENGTH_LONG).show()
        }
    }

    private fun isServiceRunning(): Boolean {
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return manager.getRunningServices(Integer.MAX_VALUE)
            .any { it.service.className == ScreenRecordingService::class.java.name }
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

    // Called from your ScreenRecordingOptionsScreen onStart callback
    private fun startScreenRecordingFlow(audioSource: ScreenAudioSource) {
        if (audioSource != ScreenAudioSource.NONE) {
            // Placeholder for other audio sources not yet implemented
            Toast.makeText(this, "Only No Audio implemented yet", Toast.LENGTH_SHORT).show()
            return
        }
        launchScreenCapture(audioSource)
    }

    private fun launchScreenCapture(audioSource: ScreenAudioSource) {
        selectedAudioSource = audioSource
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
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

    // In your MainActivity or wherever you handle navigation
    private fun observeScreenRecordingResults() {
        ScreenRecordingResultBus.latestFile.observe(this) { filePath ->
            if (filePath != null) {
                // Navigate to ScreenRecordingReviewScreen
                // Example using your navigation system:
                navigateToScreenRecordingReview(filePath)

                // Clear the value to prevent re-navigation
                ScreenRecordingResultBus.latestFile.value = null
            }
        }
    }

    private fun navigateToScreenRecordingReview(filePath: String) {
        setContent {
            VoiceScreenRecorderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ScreenRecordingReviewScreen(
                        filePath = filePath,
                        onSaved = {
                            Toast.makeText(this@MainActivity, "Screen recording saved!", Toast.LENGTH_SHORT).show()
                            showMain()
                        },
                        onDeleted = {
                            Toast.makeText(this@MainActivity, "Recording deleted", Toast.LENGTH_SHORT).show()
                            showMain()
                        },
                        onBack = { showMain() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }


}
