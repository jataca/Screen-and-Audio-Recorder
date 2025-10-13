package com.jataca.voicescreenrecorder.ui
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.lifecycle.MutableLiveData

object ScreenRecordingResultBus {
    val latestFile = MutableLiveData<String?>()
}

class ScreenRecordingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.jataca.voicescreenrecorder.SCREEN_RECORDING_DONE") {
            ScreenRecordingResultBus.latestFile.postValue(
                intent.getStringExtra("file_path")
            )
        }
    }
}
