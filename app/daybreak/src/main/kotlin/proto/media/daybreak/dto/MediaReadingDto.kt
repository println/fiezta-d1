package proto.media.daybreak.dto

import proto.media.daybreak.config.MediaDefaults

data class MediaReadingDto(
    val hasMedia: Boolean,
    val playing: Boolean,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val playbackRate: Double,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val canSkipNext: Boolean,
    val canSkipPrevious: Boolean,
    val trackId: String = "",
    val mediaUri: String = "",
    val nextSample: Double = 0.0,
    val live: Boolean = false
) {
    fun positionMillisAfter(sinceReadMillis: Long): Long {
        val read = (positionSeconds * MediaDefaults.MILLIS_PER_SECOND).toLong()
        if (!playing) return read
        return read + (sinceReadMillis.coerceIn(0L, (nextSample * MediaDefaults.MILLIS_PER_SECOND).toLong()) * playbackRate).toLong()
    }

    val trackIdentity: String
        get() = trackId.ifEmpty { listOf(mediaUri, title, artist).joinToString(MediaDefaults.TRACK_IDENTITY_SEPARATOR) }

    companion object {
        val EMPTY = MediaReadingDto(
            hasMedia = false,
            playing = false,
            positionSeconds = 0.0,
            durationSeconds = 0.0,
            playbackRate = 0.0,
            title = "",
            artist = "",
            artworkUrl = "",
            canSkipNext = false,
            canSkipPrevious = false
        )
    }
}
