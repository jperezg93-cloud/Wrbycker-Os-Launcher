package com.wrbycker.os.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ActiveMediaSnapshot(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val hasSession: Boolean get() = title.isNotBlank() || packageName.isNotBlank()
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Encapsulates NotificationListenerService + MediaSessionManager behind a clean interface
 * with graceful degradation when notification access has not yet been granted by the user.
 */
interface MediaNotificationsBridge {
    val activeMedia: StateFlow<ActiveMediaSnapshot>
    val badgeCounts: StateFlow<Map<String, Int>>
    val isListenerGranted: StateFlow<Boolean>

    fun refreshAccessState(context: Context)
    fun openNotificationAccessSettings(context: Context)
    fun playPause(): Boolean
    fun skipNext(): Boolean
    fun skipPrevious(): Boolean
}

object DefaultMediaNotificationsBridge : MediaNotificationsBridge {
    private val _activeMedia = MutableStateFlow(ActiveMediaSnapshot())
    override val activeMedia: StateFlow<ActiveMediaSnapshot> = _activeMedia.asStateFlow()

    private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

    private val _isListenerGranted = MutableStateFlow(false)
    override val isListenerGranted: StateFlow<Boolean> = _isListenerGranted.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    override fun refreshAccessState(context: Context) {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val granted = enabled.contains(context.packageName)
        _isListenerGranted.value = granted
        if (granted) {
            refreshMediaSession(context)
        } else {
            clearSessionAndBadges()
        }
    }

    internal fun clearSessionAndBadges() {
        activeController = null
        _activeMedia.value = ActiveMediaSnapshot()
        _badgeCounts.value = emptyMap()
    }

    override fun openNotificationAccessSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    override fun playPause(): Boolean {
        val controller = activeController ?: return false
        val state = controller.playbackState?.state
        return runCatching {
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
            true
        }.getOrDefault(false)
    }

    override fun skipNext(): Boolean {
        val controller = activeController ?: return false
        return runCatching {
            controller.transportControls.skipToNext()
            true
        }.getOrDefault(false)
    }

    override fun skipPrevious(): Boolean {
        val controller = activeController ?: return false
        return runCatching {
            controller.transportControls.skipToPrevious()
            true
        }.getOrDefault(false)
    }

    internal fun updateNotifications(notifications: Array<StatusBarNotification>?) {
        if (notifications == null) return
        val counts = mutableMapOf<String, Int>()
        notifications.forEach { sbn ->
            if (!sbn.isOngoing) {
                counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + 1
            }
        }
        _badgeCounts.value = counts
    }

    internal fun refreshMediaSession(context: Context) {
        runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return
            val component = ComponentName(context, WrbyckerNotificationListenerService::class.java)
            val controllers = manager.getActiveSessions(component)
            val chosen = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()
            activeController = chosen
            if (chosen == null) {
                _activeMedia.value = ActiveMediaSnapshot()
                return
            }
            val meta = chosen.metadata
            val pb = chosen.playbackState
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: ""
            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val position = pb?.position ?: 0L
            val playing = pb?.state == PlaybackState.STATE_PLAYING

            _activeMedia.update {
                ActiveMediaSnapshot(
                    packageName = chosen.packageName.orEmpty(),
                    title = title,
                    artist = artist,
                    albumArt = art,
                    isPlaying = playing,
                    positionMs = position.coerceAtLeast(0L),
                    durationMs = duration.coerceAtLeast(0L)
                )
            }
        }
    }
}

class WrbyckerNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        DefaultMediaNotificationsBridge.refreshAccessState(applicationContext)
        runCatching {
            DefaultMediaNotificationsBridge.updateNotifications(activeNotifications)
        }
        DefaultMediaNotificationsBridge.refreshMediaSession(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        runCatching {
            DefaultMediaNotificationsBridge.updateNotifications(activeNotifications)
        }
        DefaultMediaNotificationsBridge.refreshMediaSession(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        DefaultMediaNotificationsBridge.clearSessionAndBadges()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        runCatching {
            DefaultMediaNotificationsBridge.updateNotifications(activeNotifications)
        }
        DefaultMediaNotificationsBridge.refreshMediaSession(applicationContext)
    }
}
