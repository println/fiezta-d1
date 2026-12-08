package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.dto.MediaStateDto.Playback
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer

class SessionLifecycleTest {

    private val clock = TestClock()
    private val store = InMemorySlotStore()

    private fun server() = MediaServer(clock::read, clock::scheduleAt, slotStore = store)

    @Test
    fun `what was playing is remembered in the server slot`() {
        val session = server().register(FakeRenderer(id = "car"))
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", positionSeconds = 90.0)))

        val snapshot = store.load()

        assertEquals("Tiny Desk", snapshot?.track?.title)
        assertEquals(90_000L, snapshot?.positionMillis)
        assertEquals("https://www.youtube.com/watch?v=abc", snapshot?.uri)
    }

    @Test
    fun `a cold start restores the last track without claiming it plays`() {
        val first = server().register(FakeRenderer(id = "car"))
        first.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        first.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk", positionSeconds = 90.0)))

        val restarted = server().register(FakeRenderer(id = "car"))

        assertEquals("Tiny Desk", restarted.state.track.title)
        assertEquals(90_000L, restarted.state.progress.positionMillis)
        assertEquals(Playback.PAUSED, restarted.state.playback)
        assertEquals(RendererAvailability.ABSENT, restarted.state.renderer.availability)
    }

    @Test
    fun `a restored track stays paused once the renderer is ready until someone plays`() {
        val first = server().register(FakeRenderer(id = "car"))
        first.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        first.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk")))

        val restarted = server().register(FakeRenderer(id = "car"))
        restarted.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))

        assertEquals(Playback.PAUSED, restarted.state.playback)
    }

    @Test
    fun `a renderer coming back announces itself and the card follows`() {
        val session = server().register(FakeRenderer(id = "car"))
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        session.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk")))

        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.ABSENT))
        assertEquals(Playback.PAUSED, session.state.playback)

        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.STARTING))
        assertEquals(Playback.CONNECTING, session.state.playback)

        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        assertEquals(Playback.PLAYING, session.state.playback)
        assertEquals("Tiny Desk", session.state.track.title)
    }

    @Test
    fun `registering the same renderer again is the same session`() {
        val server = server()
        val renderer = FakeRenderer(id = "car")
        val first = server.register(renderer)

        assertSame(first, server.register(renderer))
    }

    @Test
    fun `another renderer gets a session of its own, finding the slot`() {
        val server = server()
        val car = server.register(FakeRenderer(id = "car"))
        car.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        car.report(RendererEventDto.Read(playingVideo(title = "Tiny Desk")))

        val phone = server.register(FakeRenderer(id = "phone"))

        assertNotSame(car, phone)
        assertEquals("phone", phone.state.renderer.id)
        assertEquals("Tiny Desk", phone.slot?.track?.title)
        assertEquals("Tiny Desk", phone.state.track.title)
        assertEquals(Playback.PAUSED, phone.state.playback)
    }

    @Test
    fun `a closed session stops accepting reports`() {
        val server = server()
        val car = server.register(FakeRenderer(id = "car"))
        car.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        server.register(FakeRenderer(id = "phone"))

        car.report(RendererEventDto.Read(playingVideo(title = "Ghost")))

        assertEquals("", car.state.track.title)
    }

    @Test
    fun `a command with no renderer attached is discarded`() {
        val server = server()
        val renderer = FakeRenderer(id = "car")
        val session = server.register(renderer)
        val handle = server.connect(RecordingClient())

        handle.play()

        assertEquals(RendererAvailability.ABSENT, session.state.renderer.availability)
        assertTrue(renderer.commands.isEmpty())
        assertNull(session.pendingCommand)
    }

    @Test
    fun `a page with no metadata is not worth remembering`() {
        val session = server().register(FakeRenderer(id = "car"))
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))

        assertNull(store.load())
    }
}
