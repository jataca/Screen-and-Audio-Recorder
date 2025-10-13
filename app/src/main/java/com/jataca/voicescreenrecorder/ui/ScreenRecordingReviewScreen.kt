package com.jataca.voicescreenrecorder.ui

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ScreenRecordingReviewScreen(
    filePath: String,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val file = remember(filePath) { File(filePath) }
    var isPlaying by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    val coroutineScope = rememberCoroutineScope()

    // Handle play/pause state changes outside AndroidView
    LaunchedEffect(isPlaying, videoView) {
        videoView?.let { vv ->
            if (isPlaying) {
                vv.start()
            } else {
                vv.pause()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Screen Recording Preview", style = MaterialTheme.typography.headlineSmall)

        // Video preview
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(file.absolutePath)
                    val mediaController = MediaController(ctx)
                    setMediaController(mediaController)
                    mediaController.setAnchorView(this)
                    setOnPreparedListener { mediaPlayer ->
                        mediaPlayer.isLooping = false
                    }
                    setOnCompletionListener {
                        isPlaying = false
                    }
                    videoView = this // Store reference
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .padding(8.dp)
        )

        // Play/Stop button
        Button(
            onClick = { isPlaying = !isPlaying },
            modifier = Modifier.fillMaxWidth(0.6f)
        ) {
            Text(if (isPlaying) "Stop" else "Play")
        }

        // Action buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    coroutineScope.launch {
                        val success = saveToMediaStore(context, file)
                        if (success) {
                            file.delete() // Remove temp file after successful save
                            onSaved()
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Save")
            }

            OutlinedButton(
                onClick = {
                    file.delete()
                    onDeleted()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Delete")
            }
        }

        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Back")
        }
    }
}

private suspend fun saveToMediaStore(context: Context, src: File): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            val name = "ScreenRecording_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenRecords")
                }
            }
            val uri: Uri? = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                values
            )
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
