package com.lithiofactor.launcher

import android.app.PendingIntent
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
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat

class IslandNotificationListener : NotificationListenerService() {
    companion object {
        const val ACTION_MEDIA_CONTROL = "com.lithiofactor.launcher.MEDIA_CONTROL"

        @Volatile var latestTitle: String = "LithioFactor"
            private set
        @Volatile var latestDetail: String = "Your live activities appear here"
            private set
        @Volatile var latestIsMedia: Boolean = false
            private set
        @Volatile var latestIsPlaying: Boolean = false
            private set
        @Volatile var latestNotificationCount: Int = 0
            private set
        @Volatile var latestNotificationIntent: PendingIntent? = null
            private set
    }

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishBestContent()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            if (state?.state != PlaybackState.STATE_PLAYING &&
                state?.state != PlaybackState.STATE_BUFFERING &&
                state?.state != PlaybackState.STATE_CONNECTING
            ) {
                refreshActiveSessions()
            }
            publishBestContent()
        }
        override fun onSessionDestroyed() {
            setActiveController(null)
            publishBestContent()
        }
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
            publishBestContent()
        }
    }

    override fun onListenerDisconnected() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        setActiveController(null)
        sessionManager = null
        latestNotificationIntent = null
        latestNotificationCount = 0
        publish("LithioFactor", "Notification access is off", media = false, playing = false)
        super.onListenerDisconnected()
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(this, IslandNotificationListener::class.java)
            )
        }
    }

    private fun refreshActiveSessions() {
        val controllers = runCatching {
            sessionManager?.getActiveSessions(
                ComponentName(this, IslandNotificationListener::class.java)
            ).orEmpty()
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
        if (activeController == controller) return
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = controller
        runCatching { activeController?.registerCallback(controllerCallback) }
    }

    private fun currentNotifications(): List<StatusBarNotification> {
        return runCatching {
            activeNotifications.orEmpty()
                .filter { it.packageName != packageName }
                .filterNot { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
                .sortedByDescending { it.postTime }
        }.getOrDefault(emptyList())
    }

    private fun publishBestContent() {
        val controller = activeController
        val state = controller?.playbackState?.state
        val metadata = controller?.metadata
        val playing = state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_CONNECTING
        val mediaTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
        val mediaArtist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""

        val notifications = currentNotifications()
        latestNotificationCount = notifications.size

        if (playing && mediaTitle != null) {
            latestNotificationIntent = null
            publish(
                title = mediaTitle,
                detail = listOf(mediaArtist, "Now playing").filter(String::isNotBlank).joinToString(" · "),
                media = true,
                playing = true
            )
            return
        }

        val latest = notifications.firstOrNull()
        if (latest != null) {
            val extras = latest.notification.extras
            latestNotificationIntent = latest.notification.contentIntent
            val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)
                ?.toString()?.takeIf(String::isNotBlank)
                ?: latest.packageName.substringAfterLast('.')
            val detail = (
                extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT)
                    ?: extras.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT)
                )?.toString().orEmpty().ifBlank {
                    latest.notification.category
                        ?.replaceFirstChar { it.uppercase() }
                        .orEmpty()
                }

            publish(title, detail, media = false, playing = false)
            return
        }

        if (metadata != null && mediaTitle != null) {
            val detail = listOf(mediaArtist, "Paused").filter(String::isNotBlank).joinToString(" · ")
            latestNotificationIntent = null
            publish(mediaTitle, detail, media = true, playing = false)
        } else {
            latestNotificationIntent = null
            publish("LithioFactor", "Your live activities appear here", media = false, playing = false)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        publishBestContent()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        publishBestContent()
    }

    private fun publish(title: String, detail: String, media: Boolean, playing: Boolean) {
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
                .putExtra("count", latestNotificationCount)
        )
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(mediaControlReceiver) }
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsChanged) }
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        super.onDestroy()
    }
}
