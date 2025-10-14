package com.jataca.voicescreenrecorder.screen

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.widget.ImageButton
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jataca.voicescreenrecorder.R
import com.jataca.voicescreenrecorder.ui.ScreenAudioSource
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import android.provider.Settings
import android.util.Log

private const val ACTION_BROADCAST_DONE = "com.jataca.voicescreenrecorder.SCREEN_RECORDING_DONE"
private const val EXTRA_FILE_PATH = "file_path"

class ScreenRecordingService : Service() {


    companion object {
        private const val CHANNEL_ID = "screen_record_channel"
        private const val NOTIF_ID = 42
        private const val EXTRA_RESULT_CODE = "res_code"
        private const val EXTRA_RESULT_DATA = "res_data"
        private const val EXTRA_AUDIO_SOURCE = "audio_src"
        private const val ACTION_STOP = "action_stop"
        private const val ACTION_PAUSE = "action_pause"
        private const val ACTION_RESUME = "action_resume"

        fun start(ctx: Context, resultCode: Int, data: Intent, audio: ScreenAudioSource) {
            val i = Intent(ctx, ScreenRecordingService::class.java)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
                .putExtra(EXTRA_AUDIO_SOURCE, audio.name)
            ContextCompat.startForegroundService(ctx, i)
        }
        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, ScreenRecordingService::class.java).setAction(ACTION_STOP))
        }

    }

    private var mediaProjection: MediaProjection? = null
    private var mediaRecorder: MediaRecorder? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private var projectionCallbackRegistered = false
    private var outputFile: File? = null
    private var isPaused = false
    private var audioSource: ScreenAudioSource = ScreenAudioSource.NONE

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("ScreenRecordingService", "=== onStartCommand START ===")

        when (intent?.action) {
            ACTION_STOP -> { stopRecording(true); stopSelf(); return START_NOT_STICKY }
            ACTION_PAUSE -> { pauseRecording(); updateNotification() }
            ACTION_RESUME -> { resumeRecording(); updateNotification() }
        }

        if (mediaProjection == null && intent != null &&
            intent.hasExtra(EXTRA_RESULT_CODE) && intent.hasExtra(EXTRA_RESULT_DATA)
        ) {
            audioSource = runCatching {
                ScreenAudioSource.valueOf(intent.getStringExtra(EXTRA_AUDIO_SOURCE) ?: "NONE")
            }.getOrDefault(ScreenAudioSource.NONE)

            startForeground(NOTIF_ID, buildNotification("Preparing...", canPause = false))
            val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_OK)
            val data = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
            mediaProjection = mgr.getMediaProjection(code, data!!)
            registerProjectionCallbackIfNeeded()
            startRecorder()
        }

        Log.d("ScreenRecordingService", "=== onStartCommand END ===")
        return START_STICKY
    }

    private fun registerProjectionCallbackIfNeeded() {
        if (mediaProjection != null && !projectionCallbackRegistered) {
            mediaProjection!!.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.d("ScreenRecordingService", "MediaProjection onStop()")
                    stopRecording(save = true)
                    stopSelf()
                }
            }, Handler(Looper.getMainLooper()))
            projectionCallbackRegistered = true
        }
    }

    private fun startRecorder() {
        Log.d("ScreenRecordingService", "Starting recorder")
        val metrics = resources.displayMetrics
        var width = metrics.widthPixels
        var height = metrics.heightPixels
        if (width % 2 != 0) width--
        if (height % 2 != 0) height--
        val density = metrics.densityDpi
        Log.d("ScreenRecordingService", "Screen dimensions: ${width}x${height}, density: $density")

        val dir = File(getExternalFilesDir(null), "recordings").apply { mkdirs() }
        outputFile = File(dir, "Screen_${System.currentTimeMillis()}.mp4")
        Log.d("ScreenRecordingService", "Output file: ${outputFile!!.absolutePath}")

        try {
            mediaRecorder = MediaRecorder().apply {
                // Configure audio source based on selection
                when (audioSource) {
                    ScreenAudioSource.MICROPHONE -> {
                        setAudioSource(MediaRecorder.AudioSource.MIC)
                    }
                    ScreenAudioSource.INTERNAL -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            // Use UNPROCESSED for internal audio capture
                            setAudioSource(MediaRecorder.AudioSource.UNPROCESSED)
                        } else {
                            // Fallback to MIC for older versions
                            setAudioSource(MediaRecorder.AudioSource.MIC)
                        }
                    }
                    ScreenAudioSource.NONE -> {
                        // No audio source configured
                    }
                }

                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

                // Configure audio encoder only if audio source is set
                if (audioSource != ScreenAudioSource.NONE) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(128_000)
                    setAudioSamplingRate(44_100)
                }

                setOutputFile(outputFile!!.absolutePath)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(width, height)
                setVideoEncodingBitRate(4_000_000)
                setVideoFrameRate(30)
                Log.d("ScreenRecordingService", "MediaRecorder configured, preparing...")
                prepare()
                Log.d("ScreenRecordingService", "MediaRecorder prepared successfully")
            }

            // MUST be after registerCallback
            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "screen_record",
                width, height, density,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mediaRecorder!!.surface,
                null,
                null
            )

            mediaRecorder?.start()
            Log.d("ScreenRecordingService", "Recording started with audio source: $audioSource")
            updateNotification()
        } catch (e: Exception) {
            Log.e("ScreenRecordingService", "Failed to start recorder", e)
            cleanupRecorder()
            stopSelf()
        }
    }


    private fun pauseRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !isPaused) {
            runCatching { mediaRecorder?.pause() }
            isPaused = true
        }
    }

    private fun resumeRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isPaused) {
            runCatching { mediaRecorder?.resume() }
            isPaused = false
        }
    }

    private fun stopRecording(save: Boolean) {
        if (mediaRecorder == null) return
        runCatching {
            if (isPaused && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) mediaRecorder?.resume()
            mediaRecorder?.stop()
        }
        val finishedFile = outputFile
        cleanupRecorder()
        if (finishedFile != null && finishedFile.exists() && finishedFile.length() > 0L) {
            // Make the intent explicit by setting the component class
            val intent = Intent(ACTION_BROADCAST_DONE).apply {
                putExtra(EXTRA_FILE_PATH, finishedFile.absolutePath)
                setClass(this@ScreenRecordingService, com.jataca.voicescreenrecorder.ui.ScreenRecordingReceiver::class.java)
            }
            sendBroadcast(intent)
        } else {
            finishedFile?.delete()
        }
        outputFile = null
    }


    private fun persistToMediaStore(src: File) {
        try {
            val name = "ScreenRecording_" +
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
            val values = android.content.ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenRecords")
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                contentResolver.openOutputStream(uri)?.use { out ->
                    FileOutputStream(src, false).channel.use { }
                    src.inputStream().use { input -> out.use { input.copyTo(out) } }
                }
                Log.d("ScreenRecordingService", "Recording saved to MediaStore: $name")
                src.delete()
            }
        } catch (e: Exception) {
            Log.e("ScreenRecordingService", "Failed to persist video", e)
        }
    }


    override fun onDestroy() {
        stopRecording(true)
        mediaProjection?.stop()
        super.onDestroy()
    }

    private fun buildNotification(
        status: String,
        canPause: Boolean
    ): Notification {
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, ScreenRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val pause = PendingIntent.getService(
            this, 2,
            Intent(this, ScreenRecordingService::class.java)
                .setAction(if (isPaused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Screen recording")
            .setContentText(status)
            .setOngoing(true)
            .addAction(
                0,
                if (isPaused) "Resume" else "Pause",
                if (canPause) pause else null
            )
            .addAction(0, "Stop", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        return builder.build()
    }

    private fun updateNotification() {
        val mgr = getSystemService(NotificationManager::class.java)
        val text = when {
            mediaRecorder == null -> "Idle"
            isPaused -> "Paused"
            else -> "Recording..."
        }
        mgr.notify(NOTIF_ID, buildNotification(text, mediaRecorder != null))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val mgr = getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Screen Recording",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
            Log.d("ScreenRecordingService", "Notification channel created")
        }
    }

    private fun cleanupRecorder() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
    }

    private fun hasOverlayPermission(): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

}
