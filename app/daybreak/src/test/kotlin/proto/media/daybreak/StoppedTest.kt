package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.daybreak.dto.MediaStateDto.Playback
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer

class StoppedTest {

    private val clock = TestClock()
    private val renderer = FakeRenderer()
    private val server = MediaServer(clock::read, clock::scheduleAt)
    private val session = server.register(renderer)
    private val client = RecordingClient()
    private val handle = server.connect(client)

    init {
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk")))
    }

    @Test
    fun `the client hears the position going back to the start after a stop`() {
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", positionSeconds = 117.0)))
        handle.stop()
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", positionSeconds = 0.0, playing = false)))

        assertEquals(0L, client.last.progress.positionMillis)
    }

    @Test
    fun `stopping is not the same as pausing`() {
        handle.stop()

        assertEquals(Playback.STOPPED, session.state.playback)
    }

    @Test
    fun `a stop keeps the metadata, so the card still says what it was`() {
        handle.stop()

        assertEquals("Tiny Desk", session.state.track.title)
    }

    @Test
    fun `a page that keeps reporting the same paused track stays stopped`() {
        handle.stop()

        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", playing = false)))

        assertEquals(Playback.STOPPED, session.state.playback)
    }

    @Test
    fun `playing again leaves the stopped state`() {
        handle.stop()

        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", playing = true)))

        assertEquals(Playback.PLAYING, session.state.playback)
    }

    @Test
    fun `another track leaves the stopped state even before it plays`() {
        handle.stop()

        session.report(RendererEventDto.Read(playingVideo(title = "Another one", playing = false)))

        assertEquals(Playback.PAUSED, session.state.playback)
    }

    @Test
    fun `a stopped session that also loses its renderer still says stopped`() {
        handle.stop()

        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.ABSENT))

        assertEquals(Playback.STOPPED, session.state.playback)
    }


    @Test
    fun `asking to play right after a stop publishes the optimistic state`() {
        handle.stop()

        handle.play()

        assertEquals(Playback.PLAYING, session.state.playback)
    }
}
