package com.arshilgenius.aiequilizer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class AudioSessionReceiver : BroadcastReceiver() {

    companion object {
        const val TAG = "AudioSessionReceiver"
        const val ACTION_OPEN_SESSION = "android.media.action.OPEN_AUDIO_EFFECT_CONTROL_SESSION"
        const val ACTION_CLOSE_SESSION = "android.media.action.CLOSE_AUDIO_EFFECT_CONTROL_SESSION"
        const val ACTION_AUDIO_SESSION = ACTION_OPEN_SESSION
        const val EXTRA_AUDIO_SESSION = "android.media.extra.AUDIO_SESSION"
        const val EXTRA_PACKAGE_NAME = "android.media.extra.PACKAGE_NAME"
        const val EXTRA_SESSION_ID = EXTRA_AUDIO_SESSION
        const val EXTRA_PACKAGE = EXTRA_PACKAGE_NAME
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        try {
            val action = intent.action ?: return
            val sessionId = intent.getIntExtra(EXTRA_AUDIO_SESSION, -1)
            if (sessionId <= 0) return
            val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
            when (action) {
                ACTION_OPEN_SESSION -> AudioProcessingManager.onSessionOpened(sessionId, pkg)
                ACTION_CLOSE_SESSION -> AudioProcessingManager.onSessionClosed(sessionId)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to handle audio session broadcast", t)
        }
    }
}
