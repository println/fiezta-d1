package proto.media.fiezta.app.features.domain.core.media

import proto.media.daybreak.dto.MediaAction
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaStateDto.Playback
import proto.media.fiezta.player.NowPlaying

object NowPlayingMapping {

    fun toNowPlaying(state: MediaStateDto) = NowPlaying(
        state = stateOf(state.playback),
        title = state.track.title,
        artist = state.track.artist,
        artworkUrl = state.track.artworkUrl,
        durationMillis = state.progress.durationMillis,
        positionMillis = state.progress.positionMillis,
        speed = state.progress.speed,
        updatedAtMillis = state.progress.updatedAtMillis,
        actions = state.capabilities.allowed.mapNotNull(::actionOf).toSet(),
        errorMessage = state.error.orEmpty(),
        queue = queueOf(state.queue.window())
    )

    private fun queueOf(queue: MediaQueueDto) = NowPlaying.Queue(
        title = queue.title,
        entries = queue.entries.map { NowPlaying.QueueEntry(it.id, it.title, it.subtitle, it.iconUrl) },
        currentIndex = queue.cursor
    )

    private fun stateOf(playback: Playback) = when (playback) {
        Playback.NONE -> NowPlaying.State.NONE
        Playback.CONNECTING -> NowPlaying.State.CONNECTING
        Playback.BUFFERING -> NowPlaying.State.BUFFERING
        Playback.PLAYING -> NowPlaying.State.PLAYING
        Playback.PAUSED -> NowPlaying.State.PAUSED
        Playback.STOPPED -> NowPlaying.State.STOPPED
    }

    private fun actionOf(action: MediaAction) = when (action) {
        MediaAction.PLAY -> NowPlaying.Action.PLAY
        MediaAction.PAUSE -> NowPlaying.Action.PAUSE
        MediaAction.STOP -> NowPlaying.Action.STOP
        MediaAction.SEEK_TO -> NowPlaying.Action.SEEK_TO
        MediaAction.FAST_FORWARD -> NowPlaying.Action.FAST_FORWARD
        MediaAction.REWIND -> NowPlaying.Action.REWIND
        MediaAction.SKIP_TO_NEXT -> NowPlaying.Action.SKIP_TO_NEXT
        MediaAction.SKIP_TO_PREVIOUS -> NowPlaying.Action.SKIP_TO_PREVIOUS
        MediaAction.SKIP_TO_QUEUE_ITEM -> NowPlaying.Action.SKIP_TO_QUEUE_ITEM
    }
}
