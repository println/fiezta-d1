package proto.media.hyflex.api

import proto.media.hyflex.media.playback.MediaElementState

enum class PlaybackVerdict { PLAYING, PAUSED_BY_COMMAND, PAUSED_BY_PAGE, INTERRUPTED, STOPPED }

enum class AudioOutputState { ACTIVE, IDLE, FOCUS_LOST }

enum class ObservedCommandKind { PLAY, PAUSE, STOP }

data class ObservedCommand(val kind: ObservedCommandKind, val origin: String, val atMillis: Long)

data class PlaybackSnapshot(
    val verdict: PlaybackVerdict,
    val element: MediaElementState,
    val trustedPositionSeconds: Double,
    val audioOutput: AudioOutputState?,
    val lastCommand: ObservedCommand?
) {
    val expectsPlayback: Boolean
        get() = verdict == PlaybackVerdict.PLAYING ||
            verdict == PlaybackVerdict.INTERRUPTED ||
            (element == MediaElementState.NONE && lastCommand?.kind == ObservedCommandKind.PLAY)
}
