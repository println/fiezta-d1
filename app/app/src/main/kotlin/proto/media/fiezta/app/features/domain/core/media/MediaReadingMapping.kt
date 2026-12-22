package proto.media.fiezta.app.features.domain.core.media

import proto.media.daybreak.dto.MediaReadingDto
import proto.media.fiezta.browser.media.BrowserMediaState

object MediaReadingMapping {

    fun toReading(state: BrowserMediaState) = MediaReadingDto(
        hasMedia = true,
        playing = state.playing,
        positionSeconds = state.positionSeconds,
        durationSeconds = state.durationSeconds,
        playbackRate = if (state.playing) 1.0 else 0.0,
        title = state.title,
        artist = state.artist,
        artworkUrl = state.artworkUrl,
        canSkipNext = state.canSkipNext,
        canSkipPrevious = state.canSkipPrevious,
        mediaUri = state.mediaUri,
        nextSample = state.nextSample
    )
}
