package proto.media.hyflex.media.nowplaying

import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.media.control.CommandOutcome
import proto.media.hyflex.media.control.MediaCommand
import proto.media.hyflex.media.playback.MediaElementEvent
import timber.log.Timber

class MediaChannel(
    private val listeners: List<MediaListener>,
    private val attributionMillis: Long,
    private val newCommandId: () -> String,
    private val clock: () -> Long
) {

    private var active: MediaCommand? = null
    private var held: MediaState? = null
    private var published: MediaState? = null
    private var lastCommand: Pair<String, Long>? = null

    var state: MediaState? = null
        private set

    fun command(commandId: String) {
        lastCommand = commandId to clock()
    }

    fun begin(command: MediaCommand) {
        active = command
        command(command.commandId)
    }

    fun end(command: MediaCommand, outcome: CommandOutcome) {
        listeners.forEach { it.onMediaCommandEnded(command.commandId, command.name, outcome) }
        if (active !== command) return
        active = null
        command(command.commandId)
        published = null
        held?.let {
            held = null
            Timber.tag(TAG).d("[${command.commandId}] releasing held state after $outcome: ${it.playback} at ${it.positionSeconds}s")
            publish(it)
        }
    }

    fun onReading(state: MediaState) {
        if (active != null) {
            held = state
            return
        }
        publish(state)
    }

    fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) {
        val command = active
        if (command != null && command.holdsPosition(positionSeconds)) {
            Timber.tag(TAG).d("[${command.commandId}] dropped $event at ${positionSeconds}s, behind the seek")
            return
        }
        listeners.forEach { it.onMediaElementEvent(event, positionSeconds, documentId) }
    }

    fun onPlaybackVerdict(snapshot: PlaybackSnapshot) {
        listeners.forEach { it.onPlaybackVerdict(snapshot) }
    }

    private fun publish(state: MediaState) {
        val previous = published
        published = state
        if (previous == state || (state.isEmpty && (previous == null || previous.isEmpty))) return
        val attributed = state.copy(commandId = recentCommandId() ?: newCommandId())
        this.state = attributed
        listeners.forEach { it.onMediaStateChanged(attributed) }
    }

    private val MediaState.isEmpty: Boolean
        get() = presence == MediaPresence.NONE && playback != MediaPlayback.LOADING

    private fun recentCommandId(): String? {
        val (id, at) = lastCommand ?: return null
        return id.takeIf { clock() - at < attributionMillis }
    }

    private companion object {
        const val TAG = "HyflexChannel"
    }
}
