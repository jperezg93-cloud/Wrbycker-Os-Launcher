package com.wrbycker.os.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveMediaSnapshot(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isZeroPermissionMode: Boolean = true
) {
    val hasSession: Boolean get() = title.isNotBlank() || packageName.isNotBlank() || isPlaying
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Zero-permission media playback bridge backed by Android AudioManager.
 * Complies with Google Play Creator Program rules (no NotificationListenerService
 * and no BIND_NOTIFICATION_LISTENER_SERVICE). All playback telemetry stays local.
 */
interface MediaNotificationsBridge {
    val activeMedia: StateFlow<ActiveMediaSnapshot>
    val badgeCounts: StateFlow<Map<String, Int>>

    fun refreshPlaybackState(context: Context)
    fun playPause(context: Context): Boolean
    fun skipNext(context: Context): Boolean
    fun skipPrevious(context: Context): Boolean
    fun clearArtworkCache()
}

object DefaultMediaNotificationsBridge : MediaNotificationsBridge {
    private val _activeMedia = MutableStateFlow(ActiveMediaSnapshot())
    override val activeMedia: StateFlow<ActiveMediaSnapshot> = _activeMedia.asStateFlow()

    private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

    override fun refreshPlaybackState(context: Context) {
        val playing = runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audio?.isMusicActive == true
        }.getOrDefault(false)
        val previousArt = _activeMedia.value.albumArt
        if (previousArt != null && !previousArt.isRecycled) {
            previousArt.recycle()
        }
        _activeMedia.value = ActiveMediaSnapshot(
            isPlaying = playing,
            isZeroPermissionMode = true
        )
        _badgeCounts.value = emptyMap()
    }

    override fun clearArtworkCache() {
        val previousArt = _activeMedia.value.albumArt
        if (previousArt != null && !previousArt.isRecycled) {
            previousArt.recycle()
        }
        if (previousArt != null) {
            _activeMedia.value = _activeMedia.value.copy(albumArt = null)
        }
    }

    override fun playPause(context: Context): Boolean =
        dispatchKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    override fun skipNext(context: Context): Boolean =
        dispatchKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)

    override fun skipPrevious(context: Context): Boolean =
        dispatchKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    private fun dispatchKey(context: Context, keyCode: Int): Boolean {
        return runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val now = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            true
        }.getOrDefault(false)
    }
}
