package proto.media.daybreak.server

import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.dto.CapabilitiesDto
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaAction
import proto.media.daybreak.dto.MediaProgressDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaReadingDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererDto

internal object StateProjection {

    fun project(
        reading: MediaReadingDto,
        queue: MediaQueueDto,
        history: List<HistoryEntryDto>,
        echo: CommandEcho?,
        rendererId: String,
        availability: RendererAvailability,
        stopped: Boolean,
        error: String?,
        loadFailed: Boolean,
        nowMillis: Long
    ): MediaStateDto {
        val track = MediaTrackDto(
            identity = reading.trackIdentity,
            title = reading.title,
            artist = reading.artist,
            artworkUrl = reading.artworkUrl,
            uri = reading.mediaUri
        )
        val playing = MediaProgressDto(
            positionMillis = (reading.positionSeconds * MediaDefaults.MILLIS_PER_SECOND).toLong(),
            durationMillis = (reading.durationSeconds * MediaDefaults.MILLIS_PER_SECOND).toLong(),
            speed = if (reading.playing) reading.playbackRate.toFloat() else 0f,
            updatedAtMillis = nowMillis
        )
        val still = playing.copy(speed = 0f)
        val seekable = (reading.durationSeconds > 0.0 || reading.live) &&
            availability != RendererAvailability.ABSENT
        val queueActions = if (queue.entries.isEmpty()) {
            emptySet()
        } else {
            setOf(MediaAction.SKIP_TO_QUEUE_ITEM)
        }
        val restricted = CapabilitiesDto(MediaAction.ALWAYS_AVAILABLE + queueActions)
        val skips = buildSet {
            if (reading.canSkipNext || queue.hasUri(queue.cursor + 1)) add(MediaAction.SKIP_TO_NEXT)
            if (reading.canSkipPrevious || queue.hasUri(queue.cursor - 1)) add(MediaAction.SKIP_TO_PREVIOUS)
        }
        val withoutSeek = CapabilitiesDto(restricted.allowed + skips)
        val reported = if (seekable) {
            CapabilitiesDto(withoutSeek.allowed + MediaAction.SEEK_TO)
        } else {
            withoutSeek
        }
        val base = MediaStateDto(
            playback = MediaStateDto.Playback.NONE,
            renderer = RendererDto(rendererId, availability),
            track = track,
            progress = still,
            capabilities = withoutSeek,
            queue = queue,
            history = history,
            error = error
        )

        if (loadFailed) {
            return base.copy(playback = MediaStateDto.Playback.STOPPED)
        }
        if (availability == RendererAvailability.STARTING) {
            return base.copy(
                playback = MediaStateDto.Playback.CONNECTING,
                capabilities = restricted
            )
        }
        if (reading == MediaReadingDto.EMPTY) {
            return base.copy(
                playback = MediaStateDto.Playback.NONE,
                track = MediaTrackDto.EMPTY,
                progress = MediaProgressDto.NONE.copy(updatedAtMillis = nowMillis)
            )
        }
        if (echo != null && nowMillis < echo.expiresAtMillis) {
            return base.copy(
                playback = if (echo.expectsPlaying) {
                    MediaStateDto.Playback.PLAYING
                } else {
                    MediaStateDto.Playback.PAUSED
                },
                progress = if (echo.expectsPlaying) playing else still,
                capabilities = reported
            )
        }
        if (stopped) {
            return base.copy(playback = MediaStateDto.Playback.STOPPED)
        }
        if (availability == RendererAvailability.ABSENT) {
            return base.copy(
                playback = if (track.hasMetadata) {
                    MediaStateDto.Playback.PAUSED
                } else {
                    MediaStateDto.Playback.NONE
                }
            )
        }
        if (availability == RendererAvailability.LOADING) {
            return base.copy(
                playback = MediaStateDto.Playback.BUFFERING,
                capabilities = reported
            )
        }
        if (reading.hasMedia) {
            return base.copy(
                playback = if (reading.playing) {
                    MediaStateDto.Playback.PLAYING
                } else {
                    MediaStateDto.Playback.PAUSED
                },
                progress = playing,
                capabilities = reported
            )
        }
        return base.copy(
            playback = MediaStateDto.Playback.PAUSED,
            progress = MediaProgressDto.NONE.copy(updatedAtMillis = nowMillis)
        )
    }

    private fun MediaQueueDto.hasUri(index: Int): Boolean =
        entries.getOrNull(index)?.uri?.isNotEmpty() == true
}
