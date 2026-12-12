package proto.media.fiezta.browser.media

import proto.media.hyflex.api.MediaAction
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState

internal object MediaStateMapping {

    fun toBrowserState(state: MediaState, pageUrl: String?): BrowserMediaState? {
        if (state.presence == MediaPresence.NONE) return null
        return BrowserMediaState(
            playing = state.playback == MediaPlayback.PLAYING || state.playback == MediaPlayback.BUFFERING,
            positionSeconds = state.positionSeconds,
            durationSeconds = state.durationSeconds ?: 0.0,
            title = state.metadata.title,
            artist = state.metadata.artist,
            artworkUrl = state.metadata.artworkUrl.orEmpty(),
            canSkipNext = MediaAction.NEXT_TRACK in state.actions,
            canSkipPrevious = MediaAction.PREVIOUS_TRACK in state.actions,
            mediaUri = pageUrl.orEmpty(),
            nextSample = state.nextSample
        )
    }

    fun toReport(previous: BrowserMediaState?, current: BrowserMediaState?): BrowserMediaState? =
        current ?: previous?.copy(playing = false)
}
