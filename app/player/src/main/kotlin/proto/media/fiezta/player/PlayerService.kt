package proto.media.fiezta.player

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaBrowserServiceCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors
import timber.log.Timber

class PlayerService : MediaBrowserServiceCompat() {

    private lateinit var session: MediaSessionCompat
    private val artworkExecutor = Executors.newSingleThreadExecutor()
    private var artworkUrl = ""
    private var artwork: Bitmap? = null
    private var metadataKey: List<Any?>? = null
    private var publishedQueue: NowPlaying.Queue? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSessionCompat(this, TAG).apply {
            setCallback(KeyCallback())
            isActive = true
        }
        sessionToken = session.sessionToken
        instance = this
        show(nowPlaying)
    }

    override fun onDestroy() {
        instance = null
        artworkExecutor.shutdownNow()
        session.release()
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot =
        BrowserRoot(if (clientPackageName == ANDROID_AUTO_PACKAGE) CAR_ROOT_ID else EMPTY_ROOT_ID, null)
            .also { Timber.tag(TAG).d("Root ${it.rootId} for $clientPackageName") }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) {
        val items = when (parentId) {
            CAR_ROOT_ID -> listOf(
                tab(TAB_HOME, R.string.player_tab_home, R.drawable.ic_player_tab_home),
                tab(TAB_PLAYLIST, R.string.player_tab_playlist, R.drawable.ic_player_tab_playlist),
                tab(TAB_HISTORY, R.string.player_tab_history, R.drawable.ic_player_tab_history)
            )
            TAB_HOME -> listOf(openAppItem()) + library.home.map(::playableItem)
            TAB_PLAYLIST -> library.playlist.map(::playableItem)
            TAB_HISTORY -> library.history.map(::playableItem)
            else -> emptyList()
        }
        Timber.tag(TAG).d("Children of $parentId: ${items.size} item(s)")
        result.sendResult(items.toMutableList())
    }

    private fun tab(id: String, titleRes: Int, iconRes: Int): MediaItem {
        val description = MediaDescriptionCompat.Builder()
            .setMediaId(id)
            .setTitle(getString(titleRes))
            .setIconBitmap(iconBitmap(iconRes))
            .build()
        return MediaItem(description, MediaItem.FLAG_BROWSABLE)
    }

    private fun openAppItem(): MediaItem {
        val description = MediaDescriptionCompat.Builder()
            .setMediaId(OPEN_APP_ID)
            .setTitle(getString(R.string.player_open_app))
            .setIconBitmap(iconBitmap(R.drawable.ic_player_open_app))
            .build()
        return MediaItem(description, MediaItem.FLAG_PLAYABLE)
    }

    private fun playableItem(item: LibraryItem): MediaItem {
        val description = MediaDescriptionCompat.Builder()
            .setMediaId(item.id)
            .setTitle(item.title)
            .setSubtitle(item.subtitle)
        if (item.artworkUrl.isNotEmpty()) description.setIconUri(Uri.parse(item.artworkUrl))
        return MediaItem(description.build(), MediaItem.FLAG_PLAYABLE)
    }

    private fun iconBitmap(resId: Int): Bitmap {
        val drawable = getDrawable(resId)!!
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, ICON_SIZE_PX, ICON_SIZE_PX)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private var offer: PlayerOffer = PlayerOffer.Nothing

    private fun show(playing: NowPlaying) {
        offer = PlayerOffer.of(playing, library.history).also {
            if (it.playRequest() != offer.playRequest() || playing.title != card.title) {
                Timber.tag(TAG).d("Offer ${it.playRequest()} from \"${playing.title}\" and ${library.history.size} history item(s)")
            }
        }
        showOnCard(offer.card() ?: playing)
    }

    private fun PlayerOffer.card(): NowPlaying? = (this as? PlayerOffer.FromHistory)?.item?.let {
        NowPlaying.NOTHING.copy(
            state = NowPlaying.State.PAUSED,
            title = it.title,
            artist = it.subtitle,
            artworkUrl = it.artworkUrl,
            actions = setOf(NowPlaying.Action.PLAY)
        )
    }

    private var card = NowPlaying.NOTHING

    private fun showOnCard(playing: NowPlaying) {
        card = playing
        if (playing.artworkUrl != artworkUrl) loadArtwork(playing.artworkUrl)
        showMetadata(playing)
        showQueue(playing.queue)
        showState(playing)
    }

    private fun showMetadata(playing: NowPlaying) {
        val key = listOf(playing.title, playing.artist, playing.durationMillis, artwork)
        if (key == metadataKey) return
        metadataKey = key
        val builder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, playing.title.ifEmpty { getString(R.string.player_name) })
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, playing.artist)
        if (playing.durationMillis > 0) builder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, playing.durationMillis)
        artwork?.let { builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) }
        session.setMetadata(builder.build())
    }

    private fun showQueue(queue: NowPlaying.Queue) {
        if (queue.title == publishedQueue?.title && queue.entries == publishedQueue?.entries) return
        publishedQueue = queue
        Timber.tag(TAG).d("Queue \"${queue.title}\" with ${queue.entries.size} item(s)")
        if (queue.entries.isEmpty()) {
            session.setQueue(null)
            session.setQueueTitle(null)
            return
        }
        session.setQueue(queue.entries.mapIndexed(::queueItem))
        session.setQueueTitle(queue.title)
    }

    // MediaSessionCompat identifies a queue item by its position: any other numbering risks
    // QueueItem.UNKNOWN_ID, which the constructor rejects.
    private fun queueItem(position: Int, entry: NowPlaying.QueueEntry): MediaSessionCompat.QueueItem {
        val description = MediaDescriptionCompat.Builder()
            .setMediaId(entry.id.toString())
            .setTitle(entry.title)
            .setSubtitle(entry.subtitle)
        if (entry.artworkUrl.isNotEmpty()) description.setIconUri(Uri.parse(entry.artworkUrl))
        return MediaSessionCompat.QueueItem(description.build(), position.toLong())
    }

    private var publishedState: NowPlaying.State? = null

    private fun showState(playing: NowPlaying) {
        if (playing.state != publishedState) Timber.tag(TAG).d("State ${publishedState} -> ${playing.state}")
        publishedState = playing.state
        val current = playing.queue.currentIndex
        val builder = PlaybackStateCompat.Builder()
            .setActions(playing.actions.fold(ALWAYS_SENT_ACTIONS) { all, action -> all or action.flag })
            .setState(playing.state.compat, playing.positionMillis, playing.speed, playing.updatedAtMillis)
            .setActiveQueueItemId(if (current < 0) MediaSessionCompat.QueueItem.UNKNOWN_ID.toLong() else current.toLong())
            .addCustomAction(OPEN_APP_ID, getString(R.string.player_open_app), R.drawable.ic_player_open_app)
        if (playing.state == NowPlaying.State.ERROR) {
            builder.setErrorMessage(PlaybackStateCompat.ERROR_CODE_APP_ERROR, playing.errorMessage)
        }
        session.setPlaybackState(builder.build())
    }

    private fun loadArtwork(url: String) {
        artworkUrl = url
        artwork = null
        if (url.isEmpty()) return
        artworkExecutor.execute {
            val bitmap = Artwork.download(url) ?: return@execute
            main.post {
                if (artworkUrl != url) return@post
                artwork = bitmap
                showMetadata(card)
            }
        }
    }

    private val hookedKeys = mutableSetOf<HookedKey>()
    private val skipKeyGesture = SkipKeyGesture()
    private val heldSeek = object : Runnable {
        override fun run() {
            val command = skipKeyGesture.onStillHeld() ?: return
            val commandId = CommandIds.next()
            Timber.tag(TAG).d("[$commandId] skip key still held -> $command")
            runSkipCommand(command, commandId)
        }
    }

    private fun runSkipCommand(command: SkipKeyGesture.Command, commandId: String) {
        when (command) {
            SkipKeyGesture.Command.SKIP_TO_NEXT -> command(KeyEvent.KEYCODE_MEDIA_NEXT, commandId) { onSkipToNext(it) }
            SkipKeyGesture.Command.SKIP_TO_PREVIOUS -> command(KeyEvent.KEYCODE_MEDIA_PREVIOUS, commandId) { onSkipToPrevious(it) }
            SkipKeyGesture.Command.FAST_FORWARD -> command(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, commandId) { onFastForward(it) }
            SkipKeyGesture.Command.REWIND -> command(KeyEvent.KEYCODE_MEDIA_REWIND, commandId) { onRewind(it) }
        }
        main.removeCallbacks(heldSeek)
        if (command == SkipKeyGesture.Command.FAST_FORWARD || command == SkipKeyGesture.Command.REWIND) {
            main.postDelayed(heldSeek, HELD_SEEK_INTERVAL_MS)
        }
    }

    private fun hooksHandle(event: KeyEvent, commandId: String): Boolean {
        Timber.tag(TAG).d("[$commandId] key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} repeat=${event.repeatCount} longPress=${event.isLongPress}")
        if (!hookedKeys.add(HookedKey(event))) {
            Timber.tag(TAG).d("[$commandId] duplicate key ignored")
            return true
        }
        if (hookedKeys.size > HOOKED_KEYS_KEPT) hookedKeys.remove(hookedKeys.first())
        return keyListeners.any { it.onKey(event, commandId) }
    }

    private data class HookedKey(val keyCode: Int, val action: Int, val downTime: Long, val eventTime: Long) {
        constructor(event: KeyEvent) : this(event.keyCode, event.action, event.downTime, event.eventTime)
    }

    private fun command(keyCode: Int, commandId: String = CommandIds.next(), toListeners: PlayerCommandListener.(String) -> Unit) {
        if (commandListeners.isNotEmpty()) {
            Timber.tag(TAG).d("[$commandId] command ${KeyEvent.keyCodeToString(keyCode)} to ${commandListeners.size} listener(s)")
            commandListeners.forEach { it.toListeners(commandId) }
            return
        }
        val now = SystemClock.uptimeMillis()
        hooksHandle(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0), commandId)
        hooksHandle(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0), commandId)
    }

    private fun toListeners(name: String, call: PlayerCommandListener.(String) -> Unit) {
        val commandId = CommandIds.next()
        Timber.tag(TAG).d("[$commandId] $name")
        commandListeners.forEach { it.call(commandId) }
    }

    private inner class KeyCallback : MediaSessionCompat.Callback() {
        override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
            val event = mediaButtonEvent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
            val commandId = CommandIds.next()
            return hooksHandle(event, commandId) || handleSkipKey(event, commandId) || super.onMediaButtonEvent(mediaButtonEvent)
        }

        private fun handleSkipKey(event: KeyEvent, commandId: String): Boolean {
            val forward = when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> true
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> false
                else -> return false
            }
            val command = when (event.action) {
                KeyEvent.ACTION_DOWN -> skipKeyGesture.onDown(forward, repeated = event.repeatCount > 0)
                KeyEvent.ACTION_UP -> skipKeyGesture.onUp(forward)
                else -> null
            }
            Timber.tag(TAG).d("[$commandId] skip key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} -> $command")
            if (event.action == KeyEvent.ACTION_UP) main.removeCallbacks(heldSeek)
            command?.let { runSkipCommand(it, commandId) }
            return true
        }

        override fun onPlay() {
            val request = offer.playRequest()
            when (request) {
                PlayerOffer.PlayRequest.Continue -> command(KeyEvent.KEYCODE_MEDIA_PLAY) { onPlay(it) }
                is PlayerOffer.PlayRequest.OpenLibraryItem -> toListeners("play requests $request") { onPlayFromLibrary(request.id, it) }
                PlayerOffer.PlayRequest.None -> Timber.tag(TAG).d("play requests nothing")
            }
        }

        override fun onPause() = command(KeyEvent.KEYCODE_MEDIA_PAUSE) { onPause(it) }

        override fun onStop() = command(KeyEvent.KEYCODE_MEDIA_STOP) { onStop(it) }

        override fun onSkipToNext() = command(KeyEvent.KEYCODE_MEDIA_NEXT) { onSkipToNext(it) }

        override fun onSkipToPrevious() = command(KeyEvent.KEYCODE_MEDIA_PREVIOUS) { onSkipToPrevious(it) }

        override fun onFastForward() = command(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) { onFastForward(it) }

        override fun onRewind() = command(KeyEvent.KEYCODE_MEDIA_REWIND) { onRewind(it) }

        override fun onSeekTo(pos: Long) = toListeners("seek to $pos") { onSeekTo(pos, it) }

        override fun onSkipToQueueItem(id: Long) {
            val entry = publishedQueue?.entries?.getOrNull(id.toInt()) ?: return
            toListeners("skip to queue position $id, item ${entry.id}") { onSkipToQueueItem(entry.id, it) }
        }

        override fun onPlayFromSearch(query: String?, extras: Bundle?) =
            toListeners("play from search") { onPlayFromSearch(query.orEmpty(), it) }

        override fun onCustomAction(action: String?, extras: Bundle?) {
            if (action == OPEN_APP_ID) toListeners("custom action $action") { onOpenApp(it) }
            else Timber.tag(TAG).d("custom action $action ignored")
        }

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            when (mediaId) {
                null -> return
                OPEN_APP_ID -> toListeners("play from media id $mediaId") { onOpenApp(it) }
                else -> toListeners("play from media id $mediaId") { onPlayFromLibrary(mediaId, it) }
            }
        }
    }

    companion object {
        private val keyListeners = CopyOnWriteArraySet<PlayerKeyListener>()
        private val commandListeners = CopyOnWriteArraySet<PlayerCommandListener>()
        private val main = Handler(Looper.getMainLooper())
        private var instance: PlayerService? = null
        private var nowPlaying = NowPlaying.NOTHING
        private var library = PlayerLibrary.EMPTY

        fun publish(playing: NowPlaying) {
            main.post {
                nowPlaying = playing
                instance?.show(playing)
            }
        }

        fun publishLibrary(published: PlayerLibrary) {
            main.post {
                val shown = published.copy(history = PlayerHistory.shown(published.history))
                if (shown == library) return@post
                library = shown
                instance?.run {
                    listOf(TAB_HOME, TAB_PLAYLIST, TAB_HISTORY).forEach(::notifyChildrenChanged)
                    show(nowPlaying)
                }
            }
        }

        fun addCommandListener(listener: PlayerCommandListener) {
            commandListeners.add(listener)
        }

        fun removeCommandListener(listener: PlayerCommandListener) {
            commandListeners.remove(listener)
        }

        fun addKeyListener(listener: PlayerKeyListener) {
            keyListeners.add(listener)
        }

        fun removeKeyListener(listener: PlayerKeyListener) {
            keyListeners.remove(listener)
        }

        private const val TAG = "PlayerService"
        private const val HELD_SEEK_INTERVAL_MS = 400L
        private const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
        private const val EMPTY_ROOT_ID = "root"
        private const val CAR_ROOT_ID = "car_root"
        private const val TAB_HOME = "tab_home"
        private const val TAB_PLAYLIST = "tab_playlist"
        private const val TAB_HISTORY = "tab_history"
        private const val OPEN_APP_ID = "open_app"
        private const val ICON_SIZE_PX = 192
        private const val HOOKED_KEYS_KEPT = 32
        private const val ALWAYS_SENT_ACTIONS = PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH

        private val NowPlaying.State.compat: Int
            get() = when (this) {
                NowPlaying.State.PLAYING -> PlaybackStateCompat.STATE_PLAYING
                NowPlaying.State.BUFFERING -> PlaybackStateCompat.STATE_BUFFERING
                NowPlaying.State.CONNECTING -> PlaybackStateCompat.STATE_CONNECTING
                NowPlaying.State.ERROR -> PlaybackStateCompat.STATE_ERROR
                NowPlaying.State.STOPPED -> PlaybackStateCompat.STATE_STOPPED
                NowPlaying.State.PAUSED, NowPlaying.State.NONE -> PlaybackStateCompat.STATE_PAUSED
            }

        private val NowPlaying.Action.flag: Long
            get() = when (this) {
                NowPlaying.Action.PLAY -> PlaybackStateCompat.ACTION_PLAY
                NowPlaying.Action.PAUSE -> PlaybackStateCompat.ACTION_PAUSE
                NowPlaying.Action.STOP -> PlaybackStateCompat.ACTION_STOP
                NowPlaying.Action.SEEK_TO -> PlaybackStateCompat.ACTION_SEEK_TO
                NowPlaying.Action.FAST_FORWARD -> PlaybackStateCompat.ACTION_FAST_FORWARD
                NowPlaying.Action.REWIND -> PlaybackStateCompat.ACTION_REWIND
                NowPlaying.Action.SKIP_TO_NEXT -> PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                NowPlaying.Action.SKIP_TO_PREVIOUS -> PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                NowPlaying.Action.SKIP_TO_QUEUE_ITEM -> PlaybackStateCompat.ACTION_SKIP_TO_QUEUE_ITEM
            }
    }
}
