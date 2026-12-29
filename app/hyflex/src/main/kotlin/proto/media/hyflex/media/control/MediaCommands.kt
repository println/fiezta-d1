package proto.media.hyflex.media.control

import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageDisplay
import proto.media.hyflex.media.nowplaying.MediaChannel
import timber.log.Timber

class MediaCommands(private val runtime: CommandRuntime, private val channel: MediaChannel) {

    private val waiting = ArrayDeque<MediaCommand>()
    private var current: MediaCommand? = null
    private var lastReading: MediaState? = null
    private var display = PageDisplay.NORMAL

    fun enqueue(command: MediaCommand) {
        Timber.tag(TAG).d("[${command.commandId}] ${command.name} queued, ahead=${waiting.size + if (current != null) 1 else 0}")
        waiting.addLast(command)
        if (current == null) startNext()
    }

    fun onReading(reading: MediaState) {
        lastReading = reading
        current?.onReading(reading)
    }

    fun onDisplay(display: PageDisplay) {
        this.display = display
        current?.onDisplay(display)
    }

    fun onMediaReady() {
        current?.onMediaReady()
    }

    fun clear(reason: String) {
        val dropped = waiting.toList()
        waiting.clear()
        dropped.forEach { channel.end(it, CommandOutcome.CANCELLED) }
        if (dropped.isNotEmpty()) Timber.tag(TAG).d("queue cleared ($reason): dropped ${dropped.map { it.commandId }}")
        current?.cancel(reason)
        lastReading = null
    }

    private fun startNext() {
        val next = waiting.removeFirstOrNull() ?: return
        current = next
        channel.begin(next)
        next.start(runtime, lastReading, ::onEnded)
        if (current === next) next.onDisplay(display)
    }

    private fun onEnded(command: MediaCommand, outcome: CommandOutcome) {
        if (current === command) current = null
        channel.end(command, outcome)
        startNext()
    }

    private companion object {
        const val TAG = "HyflexCommands"
    }
}
