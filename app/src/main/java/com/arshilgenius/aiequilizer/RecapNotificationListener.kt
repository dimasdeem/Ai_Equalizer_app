package com.arshilgenius.aiequilizer

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import java.util.UUID

class RecapNotificationListener : NotificationListenerService() {

    companion object {
        private const val TAG = "RecapNotificationListener"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var mediaSessionManager: MediaSessionManager? = null
    private var componentName: ComponentName? = null
    private val callbacks = LinkedHashMap<String, MediaController.Callback>()
    private val controllers = LinkedHashMap<String, MediaController>()
    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list ->
            updateControllers(list ?: emptyList())
        }

    override fun onCreate() {
        super.onCreate()
        RecapStore.ensureLoaded(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        RecapStore.ensureLoaded(applicationContext)
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val component = ComponentName(this, RecapNotificationListener::class.java)
        mediaSessionManager = manager
        componentName = component
        runCatching { manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component) }
        val active = runCatching { manager.getActiveSessions(component) }.getOrNull() ?: emptyList()
        updateControllers(active)
        Log.i(TAG, "listenerConnected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        stopListening()
    }

    override fun onDestroy() {
        stopListening()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun stopListening() {
        val manager = mediaSessionManager
        val component = componentName
        if (manager != null && component != null) {
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        }
        controllers.values.forEach { controller ->
            callbacks[controller.sessionToken.toString()]?.let { callback ->
                runCatching { controller.unregisterCallback(callback) }
            }
        }
        callbacks.clear()
        controllers.clear()
    }

    private fun updateControllers(list: List<MediaController>) {
        val keys = list.map { it.sessionToken.toString() }.toSet()
        val removed = controllers.keys.filter { !keys.contains(it) }
        removed.forEach { key ->
            val controller = controllers.remove(key)
            val callback = callbacks.remove(key)
            if (controller != null && callback != null) {
                runCatching { controller.unregisterCallback(callback) }
            }
        }
        list.forEach { controller ->
            val key = controller.sessionToken.toString()
            if (!controllers.containsKey(key)) {
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        handleState(controller, state)
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        handleState(controller, controller.playbackState)
                    }
                }
                controllers[key] = controller
                callbacks[key] = callback
                runCatching { controller.registerCallback(callback, handler) }
            }
            handleState(controller, controller.playbackState)
        }
    }

    private fun handleState(controller: MediaController, state: PlaybackState?) {
        val metadata = controller.metadata ?: return
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        if (title.isBlank()) return
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val playing = state?.state == PlaybackState.STATE_PLAYING
        if (!playing) return
        val pkg = controller.packageName ?: ""
        RecapStore.record(
            RecapEvent(
                album = album,
                artist = artist,
                durationMs = 0L,
                id = UUID.randomUUID().toString(),
                isLiked = false,
                packageName = pkg,
                songTitle = title,
                timestamp = System.currentTimeMillis()
            )
        )
        AudioProcessingManager.setActivePlaybackFromListener(pkg)
    }
}

object RecapStore {
    val events = mutableStateListOf<RecapEvent>()
    private var loaded = false
    private var appContext: Context? = null

    fun ensureLoaded(context: Context) {
        appContext = context.applicationContext
        if (!loaded) {
            loaded = true
            runCatching {
                events.clear()
                events.addAll(PreferenceManager.getInstance(context).getRecapEvents())
            }
        }
    }

    private fun persist() {
        appContext?.let { ctx ->
            runCatching { PreferenceManager.getInstance(ctx).saveRecapEvents(events.toList()) }
        }
    }

    fun record(event: RecapEvent) {
        val now = event.timestamp.takeIf { it > 0 } ?: System.currentTimeMillis()
        val last = events.lastOrNull()
        if (last != null &&
            last.packageName == event.packageName &&
            last.songTitle == event.songTitle &&
            last.artist == event.artist &&
            now - last.timestamp < 60_000L
        ) {
            val delta = (now - last.timestamp).coerceAtLeast(0L)
            events[events.lastIndex] = last.copy(
                timestamp = now,
                durationMs = last.durationMs + delta
            )
        } else {
            events.add(event.copy(timestamp = now))
        }
        if (events.size > 500) events.removeAt(0)
        persist()
    }

    fun all(): List<RecapEvent> = events.toList()

    fun clear() {
        events.clear()
        persist()
    }

    fun toggleLiked(event: RecapEvent) {
        val index = events.indexOfFirst { it.id == event.id }
        if (index >= 0) {
            events[index] = events[index].copy(isLiked = !events[index].isLiked)
        } else {
            val liked = !event.isLiked
            for (i in events.indices) {
                if (events[i].songTitle == event.songTitle && events[i].artist == event.artist) {
                    events[i] = events[i].copy(isLiked = liked)
                }
            }
        }
        persist()
    }
}
