package proto.media.hyflex.media.nowplaying

import proto.media.hyflex.api.MediaAction
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageMediaMetadata

internal data class MediaStateReading(
    val documentId: String,
    val presence: String,
    val playback: String,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val title: String?,
    val artist: String?,
    val album: String?,
    val artworkUrl: String?,
    val actions: String?,
    val nextSample: Double = 0.0
) {
    fun toState(): MediaState {
        val present = enumOrNull<MediaPresence>(presence) ?: MediaPresence.NONE
        if (present == MediaPresence.NONE) return MediaState.none(documentId)
        return MediaState(
            presence = present,
            playback = enumOrNull<MediaPlayback>(playback) ?: MediaPlayback.IDLE,
            positionSeconds = positionSeconds.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0,
            durationSeconds = durationSeconds.takeIf { it.isFinite() && it > 0 },
            metadata = PageMediaMetadata(title.orEmpty(), artist.orEmpty(), album.orEmpty(), artworkUrl?.takeIf { it.isNotBlank() }),
            actions = actions.orEmpty().split(',').mapNotNull { MediaAction.fromJs(it.trim()) }.toSet(),
            documentId = documentId,
            nextSample = nextSample
        )
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) }
}
