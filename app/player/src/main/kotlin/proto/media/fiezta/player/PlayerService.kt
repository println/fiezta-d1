package proto.media.fiezta.player

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaBrowserServiceCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import java.util.concurrent.CopyOnWriteArraySet

class PlayerService : MediaBrowserServiceCompat() {

    private lateinit var session: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        session = MediaSessionCompat(this, TAG).apply {
            setCallback(KeyCallback())
            setMetadata(
                MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, getString(R.string.player_name))
                    .build()
            )
            publish(PlaybackStateCompat.STATE_PLAYING)
            isActive = true
        }
        sessionToken = session.sessionToken
    }

    override fun onDestroy() {
        session.release()
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot =
        BrowserRoot(ROOT_ID, null)

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) =
        result.sendResult(mutableListOf())

    private fun MediaSessionCompat.publish(state: Int) = setPlaybackState(
        PlaybackStateCompat.Builder()
            .setActions(SUPPORTED_ACTIONS)
            .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f)
            .build()
    )

    private val hookedKeys = mutableSetOf<HookedKey>()

    private fun hooksHandle(event: KeyEvent): Boolean {
        Log.d(TAG, "Key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} repeat=${event.repeatCount} longPress=${event.isLongPress}")
        if (!hookedKeys.add(HookedKey(event))) return true
        if (hookedKeys.size > HOOKED_KEYS_KEPT) hookedKeys.remove(hookedKeys.first())
        return keyListeners.any { it.onKey(event) }
    }

    private data class HookedKey(val keyCode: Int, val action: Int, val downTime: Long, val eventTime: Long) {
        constructor(event: KeyEvent) : this(event.keyCode, event.action, event.downTime, event.eventTime)
    }

    private var playing = true

    private fun command(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        if (!hooksHandle(down)) applyDefault(down)
        hooksHandle(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun applyDefault(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> showPlaying(true)
            KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> showPlaying(false)
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> showPlaying(!playing)
        }
    }

    private fun showPlaying(isPlaying: Boolean) {
        playing = isPlaying
        session.publish(if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED)
    }

    private inner class KeyCallback : MediaSessionCompat.Callback() {
        override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
            val event = mediaButtonEvent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
            if (!hooksHandle(event)) applyDefault(event)
            return true
        }

        override fun onPlay() = command(KeyEvent.KEYCODE_MEDIA_PLAY)

        override fun onPause() = command(KeyEvent.KEYCODE_MEDIA_PAUSE)

        override fun onStop() = command(KeyEvent.KEYCODE_MEDIA_STOP)

        override fun onSkipToNext() = command(KeyEvent.KEYCODE_MEDIA_NEXT)

        override fun onSkipToPrevious() = command(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    companion object {
        private val keyListeners = CopyOnWriteArraySet<PlayerKeyListener>()

        fun addKeyListener(listener: PlayerKeyListener) {
            keyListeners.add(listener)
        }

        fun removeKeyListener(listener: PlayerKeyListener) {
            keyListeners.remove(listener)
        }

        private const val TAG = "PlayerService"
        private const val ROOT_ID = "root"
        private const val HOOKED_KEYS_KEPT = 32
        private const val SUPPORTED_ACTIONS = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
    }
}
