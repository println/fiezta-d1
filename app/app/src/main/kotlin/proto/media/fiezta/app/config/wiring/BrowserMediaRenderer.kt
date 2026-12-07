package proto.media.fiezta.app.config.wiring

import proto.media.daybreak.contract.MediaRenderer
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer
import proto.media.daybreak.server.MediaSession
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
        lastState?.let { report(it.copy(playing = false)) }
        session.report(RendererEventDto.QueueRead(MediaQueueDto.EMPTY))
    }

    private fun resumeIfInterrupted(attached: MediaPlayback) {
        val slot = session.slot
        Timber.tag(TAG).d("Car browser up, slot ${slot?.uri} interrupted=${slot?.interrupted}")
        if (slot == null || !slot.interrupted || slot.uri.isEmpty()) return
        attached.open(slot.uri, slot.positionMillis)
    }

    private fun report(state: BrowserMediaState) {
        lastState = state
        session.report(RendererEventDto.Read(MediaReadingMapping.toReading(state)))
    }

    private fun reportQueue(queue: BrowserMediaQueue) {
        session.report(RendererEventDto.QueueRead(MediaQueueMapping.toQueue(queue)))
    }

    override fun execute(command: MediaCommandDto) {
        val media = playback ?: obtainPlayback()
        Timber.tag(TAG).d("Execute $command")
        when (command) {
            MediaCommandDto.Play -> media.play()
            MediaCommandDto.Pause -> media.pause()
            MediaCommandDto.Stop -> media.stop()
            MediaCommandDto.SkipToNext -> media.next()
            MediaCommandDto.SkipToPrevious -> media.previous()
            MediaCommandDto.FastForward -> media.seekBy(SEEK_STEP_SECONDS)
            MediaCommandDto.Rewind -> media.seekBy(-SEEK_STEP_SECONDS)
            is MediaCommandDto.SeekTo -> media.seekTo(command.positionMillis)
            is MediaCommandDto.Open -> media.open(command.uri, command.positionMillis)
            is MediaCommandDto.SkipToQueueItem -> Unit
        }
    }

    private companion object {
        const val TAG = "BrowserMediaRenderer"
        const val SEEK_STEP_SECONDS = 10
    }
}
