package proto.media.fiezta.features.domain.core.media

class PlaybackAdvanceWatch {
    private var track: String? = null
    private var lastPositionMillis: Long? = null

    fun advanced(track: String, playing: Boolean, positionMillis: Long): Boolean {
        val previous = if (track == this.track) lastPositionMillis else null
        this.track = track
        lastPositionMillis = if (playing) positionMillis else null
        return playing && previous != null && positionMillis > previous
    }
}
