package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.dto.MediaAction
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer

class QueueNavigationTest {

    private val clock = TestClock()
    private val renderer = FakeRenderer()
    private val server by lazy { MediaServer(clock::read, clock::scheduleAt) }
    private val session by lazy { server.register(renderer) }
    private val client by lazy { RecordingClient().also { server.connect(it) } }

    private fun playing(positionSeconds: Double = 1.0, queue: MediaQueueDto) {
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        session.report(RendererEventDto.Read(playingVideo(positionSeconds = positionSeconds, mediaUri = CURRENT, canSkipNext = false, canSkipPrevious = false)))
        session.report(RendererEventDto.QueueRead(queue))
        client
    }

    private fun upNext() = MediaQueueDto(
        title = "",
        entries = listOf(QueueEntryDto(0, "Current", "", "", CURRENT), QueueEntryDto(1, "Next", "", "", NEXT)),
        cursor = 0,
        shape = QueueShape.STREAM
    )

    private fun aroundCurrent() = MediaQueueDto(
        title = "",
        entries = listOf(
            QueueEntryDto(0, "Previous", "", "", PREVIOUS),
            QueueEntryDto(1, "Current", "", "", CURRENT),
            QueueEntryDto(2, "Next", "", "", NEXT)
        ),
        cursor = 1,
        shape = QueueShape.STREAM
    )

    private fun sent() = renderer.commands.last()

    @Test
    fun `next opens the next track the renderer announced`() {
        playing(queue = upNext())

        client.handle.skipToNext()

        assertEquals(MediaCommandDto.Open(NEXT, 0L), sent())
    }

    @Test
    fun `without a queue next goes to the renderer as it is`() {
        playing(queue = MediaQueueDto.EMPTY)

        client.handle.skipToNext()

        assertEquals(MediaCommandDto.SkipToNext, sent())
    }

    @Test
    fun `previous opens the track before the current one in the queue`() {
        playing(queue = aroundCurrent())

        client.handle.skipToPrevious()

        assertEquals(MediaCommandDto.Open(PREVIOUS, 0L), sent())
    }

    @Test
    fun `the history does not enter the queue`() {
        playing(queue = upNext())

        assertEquals(listOf("Current", "Next"), client.last.queue.entries.map { it.title })
    }

    @Test
    fun `previous restarts the track after three seconds`() {
        playing(positionSeconds = 10.0, queue = aroundCurrent())

        client.handle.skipToPrevious()

        assertEquals(MediaCommandDto.SeekTo(0L), sent())
    }

    @Test
    fun `previous counts the time played since the last reading`() {
        playingRead(positionSeconds = 2.0, nextSample = 2.0)
        clock.advanceTo(clock.now + 1_500L)

        client.handle.skipToPrevious()

        assertEquals(MediaCommandDto.SeekTo(0L), sent())
    }

    @Test
    fun `previous counts no further than the next reading the page promised`() {
        playingRead(positionSeconds = 2.0, nextSample = 0.5)
        clock.advanceTo(clock.now + 1_500L)

        client.handle.skipToPrevious()

        assertEquals(MediaCommandDto.Open(PREVIOUS, 0L), sent())
    }

    private fun playingRead(positionSeconds: Double, nextSample: Double) {
        playing(queue = aroundCurrent())
        val reading = playingVideo(positionSeconds = positionSeconds, mediaUri = CURRENT, canSkipNext = false, canSkipPrevious = false)
        session.report(RendererEventDto.Read(reading.copy(nextSample = nextSample)))
    }

    @Test
    fun `previous restarts the track when nothing played before`() {
        playing(queue = upNext())

        client.handle.skipToPrevious()

        assertEquals(MediaCommandDto.SeekTo(0L), sent())
    }

    @Test
    fun `a queue item opens its uri`() {
        playing(queue = upNext())

        client.handle.skipToQueueItem(1)

        assertEquals(MediaCommandDto.Open(NEXT, 0L), sent())
    }

    @Test
    fun `a queue neighbour enables next and previous even when the page reports none`() {
        playing(queue = aroundCurrent())

        val allowed = client.last.capabilities.allowed
        assertTrue(MediaAction.SKIP_TO_NEXT in allowed)
        assertTrue(MediaAction.SKIP_TO_PREVIOUS in allowed)
    }

    @Test
    fun `without a queue next and previous stay off when the page reports none`() {
        playing(queue = MediaQueueDto.EMPTY)

        val allowed = client.last.capabilities.allowed
        assertFalse(MediaAction.SKIP_TO_NEXT in allowed)
        assertFalse(MediaAction.SKIP_TO_PREVIOUS in allowed)
    }

    private companion object {
        const val PREVIOUS = "https://www.youtube.com/watch?v=previous"
        const val CURRENT = "https://www.youtube.com/watch?v=current"
        const val NEXT = "https://www.youtube.com/watch?v=next"
    }
}
