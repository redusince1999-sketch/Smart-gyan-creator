package com.smartcreator.studio.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.smartcreator.studio.MainActivity
import java.io.File

class ScreenCaptureService : Service() {

    private var compositor: VideoCompositor? = null
    private var isForegroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> {
                    val width = ensureEven(intent.getIntExtra(EXTRA_WIDTH, 720))
                    val height = ensureEven(intent.getIntExtra(EXTRA_HEIGHT, 1280))
                    val fps = intent.getIntExtra(EXTRA_FPS, 30)
                    val bitrate = intent.getIntExtra(EXTRA_BITRATE, 6)
                    val useHevc = intent.getBooleanExtra(EXTRA_HEVC, false)
                    val recordMic = intent.getBooleanExtra(EXTRA_RECORD_MIC, false)
                    val micMuted = intent.getBooleanExtra(EXTRA_MIC_MUTED, false)
                    val outPath = intent.getStringExtra(EXTRA_OUTPUT_PATH)

                    startForegroundSafe(includeMicType = recordMic)
                    if (!outPath.isNullOrBlank()) {
                        beginSession(width, height, fps, bitrate, useHevc, recordMic, micMuted, File(outPath))
                    }
                }

                ACTION_PAUSE -> compositor?.setPaused(true)
                ACTION_RESUME -> compositor?.setPaused(false)
                ACTION_SET_MIC_MUTED -> {
                    val muted = intent.getBooleanExtra(EXTRA_MIC_MUTED, false)
                    compositor?.setMicMuted(muted)
                }

                ACTION_STOP -> {
                    stopSession()
                    if (isForegroundStarted) {
                        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                        isForegroundStarted = false
                    }
                    stopSelf()
                }
            }
        } catch (t: Throwable) {
            Log.e("ScreenCaptureService", "Error in onStartCommand", t)
        }
        return START_NOT_STICKY
    }

    private fun ensureEven(value: Int): Int {
        val v = value.coerceIn(320, 1920)
        return if (v % 2 == 0) v else v - 1
    }

    private fun startForegroundSafe(includeMicType: Boolean) {
        val channelId = "smart_creator_recording_channel"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Smart Creator Studio Recording",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Smart Creator Studio")
            .setContentText("Recording MP4 studio session...")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val fgType = if (includeMicType) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                }
                startForeground(NOTIFICATION_ID, notification, fgType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundStarted = true
        }.onFailure {
            Log.w("ScreenCaptureService", "Foreground type fallback", it)
            runCatching {
                startForeground(NOTIFICATION_ID, notification)
                isForegroundStarted = true
            }
        }
    }

    private fun beginSession(
        width: Int,
        height: Int,
        fps: Int,
        bitrate: Int,
        useHevc: Boolean,
        recordMic: Boolean,
        micMuted: Boolean,
        outputFile: File
    ) {
        stopSession()
        val comp = VideoCompositor(width, height, fps, bitrate, useHevc, recordMic, outputFile)
        compositor = comp
        comp.setMicMuted(micMuted)
        if (!comp.start()) {
            Log.e("ScreenCaptureService", "Could not start VideoCompositor")
            compositor = null
        }
    }

    private fun stopSession(): File? {
        val saved = compositor?.finishAndRelease()
        compositor = null
        return saved
    }

    override fun onDestroy() {
        stopSession()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4091
        const val ACTION_START = "com.smartcreator.studio.action.START_CAPTURE"
        const val ACTION_PAUSE = "com.smartcreator.studio.action.PAUSE_CAPTURE"
        const val ACTION_RESUME = "com.smartcreator.studio.action.RESUME_CAPTURE"
        const val ACTION_SET_MIC_MUTED = "com.smartcreator.studio.action.SET_MIC_MUTED"
        const val ACTION_STOP = "com.smartcreator.studio.action.STOP_CAPTURE"

        const val EXTRA_WIDTH = "extra_width"
        const val EXTRA_HEIGHT = "extra_height"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE = "extra_bitrate"
        const val EXTRA_HEVC = "extra_hevc"
        const val EXTRA_RECORD_MIC = "extra_record_mic"
        const val EXTRA_MIC_MUTED = "extra_mic_muted"
        const val EXTRA_OUTPUT_PATH = "extra_output_path"
    }
}
