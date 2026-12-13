package com.lithiofactor.launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat

class IslandNotificationListener : NotificationListenerService() {
    companion object {
        const val ACTION_MEDIA_CONTROL = "com.lithiofactor.launcher.MEDIA_CONTROL"

        @Volatile var latestTitle: String = "LithioFactor"
            private set
        @Volatile var latestDetail: String = "Live activities ready"
            private set
        @Volatile var latestIsMedia: Boolean = false
            private set
        @Volatile var latestIsPlaying: Boolean = false
            private set
    }

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishMedia()
    }

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        chooseController(controllers.orEmpty())
    }

    private val mediaControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val controls = activeController?.transportControls ?: return
            when (intent?.getStringExtra("command")) {
                "play" -> controls.play()
                "pause" -> controls.pause()
                "previous" -> controls.skipToPrevious()
                "next" -> controls.skipToNext()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this,
            mediaControlReceiver,
            IntentFilter(ACTION_MEDIA_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(
                sessionsChanged,
                ComponentName(this, IslandNotificationListener::class.java),
                Handler(Looper.getMainLooper())
            )
            refreshActiveSessions()
            runCatching {
                activeNotifications.orEmpty().forEach { notification ->
                    if (notification.packageName != packageName) onNotificationPosted(notification)
                }
            }
        }
    }

    override fun onListenerDisconnected() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        setActiveController(null)
        sessionManager = null
        super.onListenerDisconnected()
    }

    private fun refreshActiveSessions() {
        val controllers = runCatching {
            sessionManager?.getActiveSessions(ComponentName(this, IslandNotificationListener::class.java)).orEmpty()
        }.getOrDefault(emptyList())
        chooseController(controllers)
    }

    private fun chooseController(controllers: List<MediaController>) {
        val controller = controllers.firstOrNull {
            val state = it.playbackState?.state
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_CONNECTING
        } ?: controllers.firstOrNull()
        setActiveController(controller)
    }

    private fun setActiveController(controller: MediaController?) {
        if (activeController == controller) {
            publishMedia()
            return
        }
        activeController?.unregisterCallback(controllerCallback)
        activeController = controller
        activeController?.registerCallback(controllerCallback)
        publishMedia()
    }

    private fun publishMedia() {
        val controller = activeController ?: return
        if (!Settings.canDrawOverlays(this)) return
        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: controller.packageName.substringAfterLast('.')
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""
        val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        sendIslandUpdate(
            title = title,
            detail = listOf(artist, if (playing) "Playing" else "Paused").filter { it.isNotBlank() }.joinToString(" · "),
            media = true,
            playing = playing
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || !Settings.canDrawOverlays(this)) return
        refreshActiveSessions()

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: sbn.packageName.substringAfterLast('.')
        val detail = (
            extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT)
            )?.toString().orEmpty()

        sendIslandUpdate(title, detail, media = false, playing = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (activeController != null) publishMedia()
        else sendIslandUpdate("LithioFactor", "Live activities ready", media = false, playing = false)
    }

    private fun sendIslandUpdate(title: String, detail: String, media: Boolean, playing: Boolean) {
        latestTitle = title.take(70)
        latestDetail = detail.take(110)
        latestIsMedia = media
        latestIsPlaying = playing
        sendBroadcast(
            Intent(IslandOverlayService.ACTION_UPDATE)
                .setPackage(packageName)
                .putExtra("title", latestTitle)
                .putExtra("detail", latestDetail)
                .putExtra("media", media)
                .putExtra("playing", playing)
        )
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(mediaControlReceiver) }
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        activeController?.unregisterCallback(controllerCallback)
        super.onDestroy()
    }
}
