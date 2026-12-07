package proto.media.fiezta.app.config.wiring

import android.content.Context
import android.os.Handler
import android.os.Looper
import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.contract.MediaClient
import proto.media.daybreak.dto.MediaEventDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.fiezta.app.features.domain.car.app.CarScreenLauncher
import proto.media.fiezta.app.features.domain.core.media.LibraryMapping
import proto.media.fiezta.app.features.domain.core.media.LibraryMapping.Pick
import proto.media.fiezta.app.features.domain.core.media.NowPlayingMapping
import proto.media.fiezta.player.PlayerCommandListener
import proto.media.fiezta.player.PlayerService
import timber.log.Timber

class PlayerMediaClient(
    private val context: Context,
    private val search: (String) -> Unit
) : MediaClient, PlayerCommandListener {

    private lateinit var handle: ClientHandle
    private val main = Handler(Looper.getMainLooper())

    // Position is not a Daybreak event: while playing, the card is corrected from a fresh read.
    private val positionSync = object : Runnable {
        override fun run() = show(handle.state)
    }

    override fun onConnected(handle: ClientHandle) {
        this.handle = handle
        PlayerService.addCommandListener(this)
    }

    override fun onEvent(event: MediaEventDto) {
        when (event) {
            is MediaEventDto.StateChanged -> show(event.state)
        }
    }

    private fun show(state: MediaStateDto) {
        PlayerService.publish(NowPlayingMapping.toNowPlaying(state))
        PlayerService.publishLibrary(LibraryMapping.toLibrary(state))
        main.removeCallbacks(positionSync)
        if (state.playback == MediaStateDto.Playback.PLAYING) main.postDelayed(positionSync, POSITION_SYNC_INTERVAL_MS)
    }

    override fun onPlay() = command("play") { play() }

    override fun onPause() = command("pause") { pause() }

    override fun onStop() = command("stop") { stop() }

    override fun onSkipToNext() = command("skipToNext") { skipToNext() }

    override fun onSkipToPrevious() = command("skipToPrevious") { skipToPrevious() }

    override fun onSeekTo(positionMillis: Long) = command("seekTo $positionMillis") { seekTo(positionMillis) }

    override fun onFastForward() = command("fastForward") { fastForward() }

    override fun onRewind() = command("rewind") { rewind() }

    override fun onSkipToQueueItem(id: Long) = command("skipToQueueItem $id") { skipToQueueItem(id) }

    override fun onPlayFromSearch(query: String) {
        Timber.tag(TAG).d("Player search \"$query\" straight to the car browser")
        search(query)
    }

    override fun onPlayFromLibrary(id: String) {
        when (val pick = LibraryMapping.pickOf(id)) {
            Pick.NowPlaying -> command("play now playing") { play() }
            is Pick.QueueItem -> command("skipToQueueItem ${pick.id}") { skipToQueueItem(pick.id) }
            is Pick.HistoryItem -> command("open ${pick.uri}") { open(pick.uri) }
            null -> Timber.tag(TAG).d("Unknown library item $id")
        }
    }

    override fun onOpenApp() {
        Timber.tag(TAG).d("Player asked to open the car screen")
        CarScreenLauncher.open(context)
    }

    private fun command(name: String, send: ClientHandle.() -> Unit) {
        Timber.tag(TAG).d("Player command $name, renderer ${handle.state.renderer.availability}")
        handle.send()
    }

    private companion object {
        const val TAG = "PlayerMediaClient"
        const val POSITION_SYNC_INTERVAL_MS = 5_000L
    }
}
