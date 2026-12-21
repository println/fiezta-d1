package proto.media.fiezta.app.config.wiring

import proto.media.daybreak.contract.MediaRenderer
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer
import proto.media.daybreak.server.MediaSession
import proto.media.fiezta.app.config.CommandIds
import proto.media.fiezta.app.features.domain.core.media.MediaQueueMapping
import proto.media.fiezta.app.features.domain.core.media.MediaReadingMapping
import proto.media.fiezta.browser.media.BrowserMediaListener
import proto.media.fiezta.browser.media.BrowserMediaQueue
import proto.media.fiezta.browser.media.BrowserMediaState
import proto.media.fiezta.browser.media.BrowserQueueListener
import timber.log.Timber

class BrowserMediaRenderer(
    server: MediaServer,
    private val obtainPlayback: () -> MediaPlayback
) : MediaRenderer {

    override val id = "car"

    private var playback: MediaPlayback? = null
    private var lastState: BrowserMediaState? = null
    private val session: MediaSession = server.register(this)
    private val reader = BrowserMediaListener(::report)
    private val queueReader = BrowserQueueListener(::reportQueue)

    init {
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
    }

    fun attach(attached: MediaPlayback) {
        if (playback === attached) return
        detach()
        playback = attached
        attached.addListener(reader)
        attached.addQueueListener(queueReader)
        reportQueue(attached.queue)
        resumeIfInterrupted(attached)
    }

    fun detach() {
        val detached = playback ?: return
        detached.removeListener(reader)
        detached.removeQueueListener(queueReader)
        playback = null
        lastState?.let { report(it.copy(playing = false, buffering = false)) }
        session.report(RendererEventDto.QueueRead(MediaQueueDto.EMPTY))
    }

    private fun resumeIfInterrupted(attached: MediaPlayback) {
        val slot = session.slot
        val commandId = CommandIds.next()
        Timber.tag(TAG).d("[$commandId] car browser up: slot=${slot?.uri}, position=${slot?.positionMillis}ms, interrupted=${slot?.interrupted}")
        if (slot == null || !slot.interrupted || slot.uri.isEmpty()) return
        attached.open(slot.uri, slot.positionMillis, commandId)
    }

    private fun report(state: BrowserMediaState) {
        if (state.buffering != lastState?.buffering) {
            session.report(RendererEventDto.AvailabilityChanged(if (state.buffering) RendererAvailability.LOADING else RendererAvailability.READY))
        }
        lastState = state
        session.report(RendererEventDto.Read(MediaReadingMapping.toReading(state), state.commandId))
    }

    private fun reportQueue(queue: BrowserMediaQueue) {
        session.report(RendererEventDto.QueueRead(MediaQueueMapping.toQueue(queue)))
    }

    override fun execute(command: MediaCommandDto, commandId: String) {
        val media = playback ?: obtainPlayback()
        Timber.tag(TAG).d("[$commandId] execute $command")
        when (command) {
            MediaCommandDto.Play -> media.play(commandId)
            MediaCommandDto.Pause -> media.pause(commandId)
            MediaCommandDto.Stop -> media.stop(commandId)
            MediaCommandDto.SkipToNext -> media.next(commandId)
            MediaCommandDto.SkipToPrevious -> media.previous(commandId)
            MediaCommandDto.FastForward -> media.seekBy(SEEK_STEP_SECONDS, commandId)
            MediaCommandDto.Rewind -> media.seekBy(-SEEK_STEP_SECONDS, commandId)
            is MediaCommandDto.SeekTo -> media.seekTo(command.positionMillis, commandId)
            is MediaCommandDto.Open -> media.open(command.uri, command.positionMillis, commandId)
            is MediaCommandDto.SkipToQueueItem -> Unit
        }
    }

    private companion object {
        const val TAG = "BrowserMediaRenderer"
        const val SEEK_STEP_SECONDS = 10
    }
}
