package com.arshilgenius.aiequilizer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.graphics.drawable.Icon
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.util.Log

/**
 * Foreground service that hosts the audio processing session.
 * Structure mirrors the original class: ACTION_STOP, EXTRA_CONNECTED_APP_LABEL,
 * createNotification(boolean, String), createNotificationChannel(), report(...),
 * onBind() returning null, singleton AudioSessionReceiver.
 */
class AudioProcessingService : Service() {

    companion object {
        const val TAG = "AudioProcessingService"
        const val ACTION_STOP = "com.arshilgenius.aiequilizer.ACTION_STOP_FROM_NOTIFICATION"
        const val EXTRA_CONNECTED_APP_LABEL = "extra_connected_app_label"
        private const val CHANNEL_ID = "audio_processing"
        private const val NOTIFICATION_ID = 1001
    }

    private lateinit var channelId: String
    private val notificationId: Int = NOTIFICATION_ID
    private val audioSessionReceiver = AudioSessionReceiver()
    private lateinit var stopReceiver: BroadcastReceiver

    override fun onCreate() {
        super.onCreate()
        channelId = CHANNEL_ID
        AudioProcessingManager.attachContext(applicationContext)
        createNotificationChannel()
        stopReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == ACTION_STOP) {
                    AudioProcessingManager.disableAllEffectsFromNotification()
                    stopSelf()
                }
            }
        }
        val filter = IntentFilter(ACTION_STOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stopReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(stopReceiver, filter)
        }
        val sessionFilter = IntentFilter(AudioSessionReceiver.ACTION_OPEN_SESSION).apply {
            addAction(AudioSessionReceiver.ACTION_CLOSE_SESSION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { registerReceiver(audioSessionReceiver, sessionFilter, Context.RECEIVER_NOT_EXPORTED) }
        } else {
            runCatching { registerReceiver(audioSessionReceiver, sessionFilter) }
        }
        ServiceStateManager.isAudioServiceRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AudioProcessingManager.disableAllEffectsFromNotification()
            stopSelf()
            return START_NOT_STICKY
        }
        val connectedLabel = intent?.getStringExtra(EXTRA_CONNECTED_APP_LABEL)
        val notification: Notification = createNotification(!connectedLabel.isNullOrEmpty(), connectedLabel ?: "")
        startForeground(notificationId, notification)
        ServiceStateManager.isAudioServiceRunning = true
        AudioProcessingManager.refreshPlayerDetection()
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(stopReceiver) }
        runCatching { unregisterReceiver(audioSessionReceiver) }
        ServiceStateManager.isAudioServiceRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            channelId,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.description = getString(R.string.notification_channel_description)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(connected: Boolean = false, appLabel: String = ""): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(ACTION_STOP).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (connected && appLabel.isNotBlank()) {
            getString(R.string.notification_connected_to, appLabel)
        } else {
            getString(R.string.app_name)
        }
        return Notification.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(getString(R.string.notification_channel_description))
            .setSmallIcon(R.drawable.ic_equalizer)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_equalizer),
                    getString(R.string.button_close),
                    stopIntent
                ).build()
            )
            .build()
    }

    private fun report(message: String, t: Throwable? = null) {
        Log.w(TAG, message, t)
    }
}
