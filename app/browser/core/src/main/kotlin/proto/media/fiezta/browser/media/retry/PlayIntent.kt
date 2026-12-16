package proto.media.fiezta.browser.media.retry

import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence

enum class PlayStep { WAIT, PLAY, RELOAD, CONFIRMED, GIVE_UP }

class PlayIntent {

    var commandId: String? = null
        private set
    private var documentId: String? = null
    private var attempts = 0
    private var attemptInFlight = false

    val isActive: Boolean
        get() = commandId != null

    fun start(commandId: String) {
        this.commandId = commandId
        documentId = null
        attempts = 0
        attemptInFlight = false
    }

    fun cancel() {
        commandId = null
        documentId = null
    }

    fun onDocumentCommitted(id: String) {
        if (!isActive) return
        documentId = id
        attemptInFlight = false
    }

    fun onAttemptEnded(commandId: String) {
        if (commandId == this.commandId) attemptInFlight = false
    }

    fun onMedia(documentId: String, presence: MediaPresence, playback: MediaPlayback): PlayStep {
        if (!isActive || documentId != this.documentId || presence == MediaPresence.NONE) return PlayStep.WAIT
        return when (playback) {
            MediaPlayback.PLAYING, MediaPlayback.ENDED -> PlayStep.CONFIRMED.also { cancel() }
            MediaPlayback.PAUSED, MediaPlayback.IDLE -> if (attemptInFlight) PlayStep.WAIT else nextAttempt()
            MediaPlayback.LOADING, MediaPlayback.BUFFERING -> PlayStep.WAIT
        }
    }

    fun onStalled(): PlayStep = if (isActive) nextAttempt() else PlayStep.WAIT

    private fun nextAttempt(): PlayStep {
        attemptInFlight = true
        return when (attempts++) {
            0, 2 -> PlayStep.PLAY
            1 -> PlayStep.RELOAD
            else -> PlayStep.GIVE_UP.also { cancel() }
        }
    }
}
