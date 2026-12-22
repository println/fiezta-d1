package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.dto.MediaAction
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaStateDto.Playback
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer

class DlnaTest {

    private val clock = TestClock()
    private val renderer = FakeRenderer()
    private val server = MediaServer(clock::read, clock::scheduleAt)
    private val session = server.register(renderer)
    private val client = RecordingClient()

    init {
        server.connect(client)
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
    }

    @Test
    fun `a playback error is published alongside the state`() {
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk")))
        session.report(RendererEventDto.Failed("decode error"))

        assertEquals("decode error", client.last.error)
        assertEquals(Playback.PLAYING, client.last.playback)
    }

    @Test
    fun `a media that fails to load is stopped`() {
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.LOADING))
        session.report(RendererEventDto.Failed("network error"))

        assertEquals(Playback.STOPPED, client.last.playback)
        assertEquals("network error", client.last.error)
    }

    @Test
    fun `playing again clears the error`() {
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.LOADING))
        session.report(RendererEventDto.Failed("network error"))
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        session.report(RendererEventDto.Read(playingVideo()))

        assertNull(client.last.error)
        assertEquals(Playback.PLAYING, client.last.playback)
    }

    @Test
    fun `the track carries the uri of its media`() {
        session.report(RendererEventDto.Read(playingVideo(mediaUri = "https://www.youtube.com/watch?v=xyz")))

        assertEquals("https://www.youtube.com/watch?v=xyz", client.last.track.uri)
    }

    @Test
    fun `a live media can seek backward but never past where it is`() {
        session.report(RendererEventDto.Read(playingVideo(positionSeconds = 3600.0, durationSeconds = 0.0).copy(live = true)))

        assertTrue(MediaAction.SEEK_TO in client.last.capabilities)

        server.connect(RecordingClient()).seekTo(600_000L)
        server.connect(RecordingClient()).seekTo(7_200_000L)

        assertEquals(MediaCommandDto.SeekTo(600_000L), renderer.commands[0])
        assertEquals(MediaCommandDto.SeekTo(3_600_000L), renderer.commands[1])
    }
}
