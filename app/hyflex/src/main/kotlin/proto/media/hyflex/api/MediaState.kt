package proto.media.hyflex.api

enum class MediaPresence { NONE, VIDEO, AUDIO }

enum class MediaPlayback { IDLE, LOADING, PLAYING, BUFFERING, PAUSED, ENDED }

enum class MediaAction(val jsName: String) {
    PLAY("play"),
    PAUSE("pause"),
    STOP("stop"),
    SEEK_TO("seekto"),
    SEEK_BACKWARD("seekbackward"),
    SEEK_FORWARD("seekforward"),
    NEXT_TRACK("nexttrack"),
    PREVIOUS_TRACK("previoustrack");

    companion object {
        fun fromJs(name: String): MediaAction? = values().firstOrNull { it.jsName == name }
    }
}

data class PageMediaMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String?
)

data class MediaState(
    val presence: MediaPresence,
    val playback: MediaPlayback,
    val positionSeconds: Double,
    val durationSeconds: Double?,
    val metadata: PageMediaMetadata,
    val actions: Set<MediaAction>,
    val documentId: String,
    val commandId: String? = null,
    val nextSample: Double = 0.0
) {
    companion object {
        fun none(documentId: String) = MediaState(
            MediaPresence.NONE, MediaPlayback.IDLE, 0.0, null,
            PageMediaMetadata("", "", "", null), emptySet(), documentId
        )

        fun loading(documentId: String) = none(documentId).copy(playback = MediaPlayback.LOADING)
    }
}
