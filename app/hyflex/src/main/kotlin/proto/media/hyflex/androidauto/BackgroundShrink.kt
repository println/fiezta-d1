package proto.media.hyflex.androidauto

import proto.media.hyflex.media.playback.MediaElementEvent

internal class BackgroundShrink(private val playedSeconds: Double) {

    private var waiting = false
    private var playingFrom: Double? = null

    fun waitForPlayback() {
        waiting = true
        playingFrom = null
    }

    fun cancel() {
        waiting = false
        playingFrom = null
    }

    fun shouldShrinkOn(event: MediaElementEvent, positionSeconds: Double): Boolean {
        if (!waiting) return false
        when (event) {
            MediaElementEvent.EMPTIED, MediaElementEvent.LOAD_START, MediaElementEvent.WAITING,
            MediaElementEvent.PAUSE, MediaElementEvent.SEEKED -> playingFrom = null
            MediaElementEvent.PLAYING -> playingFrom = positionSeconds
            MediaElementEvent.TIME_UPDATE -> {
                val from = playingFrom ?: positionSeconds.also { playingFrom = it }
                if (positionSeconds >= from + playedSeconds) {
                    cancel()
                    return true
                }
            }
            else -> Unit
        }
        return false
    }
}
