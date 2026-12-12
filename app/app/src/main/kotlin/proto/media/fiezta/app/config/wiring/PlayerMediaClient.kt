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

    override fun onPlay(commandId: String) = command("play", commandId) { play(commandId) }

    override fun onPause(commandId: String) = command("pause", commandId) { pause(commandId) }

    override fun onStop(commandId: String) = command("stop", commandId) { stop(commandId) }

    override fun onSkipToNext(commandId: String) = command("skipToNext", commandId) { skipToNext(commandId) }

    override fun onSkipToPrevious(commandId: String) = command("skipToPrevious", commandId) { skipToPrevious(commandId) }

    override fun onSeekTo(positionMillis: Long, commandId: String) = command("seekTo $positionMillis", commandId) { seekTo(positionMillis, commandId) }

    override fun onFastForward(commandId: String) = command("fastForward", commandId) { fastForward(commandId) }

    override fun onRewind(commandId: String) = command("rewind", commandId) { rewind(commandId) }

    override fun onSkipToQueueItem(id: Long, commandId: String) = command("skipToQueueItem $id", commandId) { skipToQueueItem(id, commandId) }

    override fun onPlayFromSearch(query: String, commandId: String) {
        Timber.tag(TAG).d("[$commandId] player search \"$query\" straight to the car browser")
        search(query)
    }

    override fun onPlayFromLibrary(id: String, commandId: String) {
        when (val pick = LibraryMapping.pickOf(id)) {
            Pick.NowPlaying -> command("play now playing", commandId) { play(commandId) }
            is Pick.QueueItem -> command("skipToQueueItem ${pick.id}", commandId) { skipToQueueItem(pick.id, commandId) }
            is Pick.HistoryItem -> command("open ${pick.uri}", commandId) { open(pick.uri, commandId) }
            null -> Timber.tag(TAG).d("[$commandId] unknown library item $id")
        }
    }

    override fun onOpenApp(commandId: String) {
        Timber.tag(TAG).d("[$commandId] player asked to open the car screen")
        CarScreenLauncher.open(context)
    }

    private fun command(name: String, commandId: String, send: ClientHandle.() -> Unit) {
        Timber.tag(TAG).d("[$commandId] player command $name, renderer ${handle.state.renderer.availability}")
        handle.send()
    }

    private companion object {
        const val TAG = "PlayerMediaClient"
        const val POSITION_SYNC_INTERVAL_MS = 5_000L
    }
}
