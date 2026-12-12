package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer
import proto.media.daybreak.server.MediaSession

class SlotTest {

    private val clock = TestClock()
    private val store = InMemorySlotStore()

    private fun server() = MediaServer(clock::read, clock::scheduleAt, slotStore = store)

    private fun MediaSession.plays(title: String, positionSeconds: Double, durationSeconds: Double = 212.0, uri: String = "https://media.example/$title") {
        report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        report(RendererEventDto.Read(playingVideo(title = title, positionSeconds = positionSeconds, durationSeconds = durationSeconds, mediaUri = uri)))
    }

    @Test
    fun `a play that does not start opens the slot at its position`() {
        val renderer = FakeRenderer()
        val server = server()
        val session = server.register(renderer)
        session.plays("Melzinho", positionSeconds = 31.0)
        session.report(RendererEventDto.Read(playingVideo(title = "Melzinho", positionSeconds = 31.0, playing = false, mediaUri = "https://media.example/Melzinho")))
        renderer.commands.clear()

        server.connect(RecordingClient()).play()
        clock.advanceTo(MediaDefaults.COMMAND_TIMEOUT_MILLIS + 1)

        assertEquals(listOf(MediaCommandDto.Play, MediaCommandDto.Open("https://media.example/Melzinho", 31_000L)), renderer.commands)
    }

    @Test
    fun `a play that starts does not open the slot`() {
        val renderer = FakeRenderer()
        val server = server()
        val session = server.register(renderer)
        session.plays("Melzinho", positionSeconds = 31.0)
        session.report(RendererEventDto.Read(playingVideo(title = "Melzinho", positionSeconds = 31.0, playing = false, mediaUri = "https://media.example/Melzinho")))
        renderer.commands.clear()

        server.connect(RecordingClient()).play()
        session.report(RendererEventDto.Read(playingVideo(title = "Melzinho", positionSeconds = 31.0, mediaUri = "https://media.example/Melzinho")))
        clock.advanceTo(MediaDefaults.COMMAND_TIMEOUT_MILLIS + 1)

        assertEquals(listOf(MediaCommandDto.Play), renderer.commands)
    }

    @Test
    fun `a starting renderer with nothing played finds an empty slot`() {
        assertNull(server().register(FakeRenderer()).slot)
    }

    @Test
    fun `another media overwrites the slot`() {
        val session = server().register(FakeRenderer())
        session.plays("Tiny Desk", positionSeconds = 90.0)

        session.plays("Opening", positionSeconds = 5.0)

        assertEquals("Opening", store.load()?.track?.title)
        assertEquals("https://media.example/Opening", session.slot?.uri)
        assertEquals(5_000L, session.slot?.positionMillis)
    }

    @Test
    fun `after a restart the renderer finds the media, its position and that it was interrupted`() {
        server().register(FakeRenderer(id = "car")).plays("Tiny Desk", positionSeconds = 90.0)

        val slot = server().register(FakeRenderer(id = "car")).slot

        assertEquals("Tiny Desk", slot?.track?.title)
        assertEquals("https://media.example/Tiny Desk", slot?.uri)
        assertEquals(90_000L, slot?.positionMillis)
        assertTrue(slot!!.interrupted)
    }

    @Test
    fun `the phone finds what the car played`() {
        server().register(FakeRenderer(id = "car")).plays("Tiny Desk", positionSeconds = 90.0)

        val phone = server().register(FakeRenderer(id = "phone"))

        assertEquals("Tiny Desk", phone.slot?.track?.title)
        assertEquals("Tiny Desk", phone.state.track.title)
    }

    @Test
    fun `the server never tells a starting renderer to play`() {
        server().register(FakeRenderer(id = "car")).plays("Tiny Desk", positionSeconds = 90.0)
        val renderer = FakeRenderer(id = "car")

        val session = server().register(renderer)
        session.report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))

        assertTrue(renderer.commands.isEmpty())
    }

    @Test
    fun `a media that reached its end was not interrupted`() {
        assertFalse(snapshot(positionMillis = 212_000L, durationMillis = 212_000L).interrupted)
    }

    @Test
    fun `a media stopped before its end was interrupted, paused on purpose included`() {
        assertTrue(snapshot(positionMillis = 90_000L, durationMillis = 212_000L).interrupted)
    }

    @Test
    fun `a media with no duration, like a live stream, was interrupted`() {
        assertTrue(snapshot(positionMillis = 90_000L, durationMillis = 0L).interrupted)
    }

    @Test
    fun `a connected renderer takes the server commands`() {
        val server = server()
        val renderer = FakeRenderer()
        server.register(renderer).plays("Tiny Desk", positionSeconds = 90.0)

        server.connect(RecordingClient()).pause()

        assertEquals(listOf<MediaCommandDto>(MediaCommandDto.Pause), renderer.commands)
    }

    private fun snapshot(positionMillis: Long, durationMillis: Long) = MediaSnapshotDto(
        uri = "https://media.example/track",
        track = MediaTrackDto.EMPTY.copy(title = "Track"),
        positionMillis = positionMillis,
        durationMillis = durationMillis,
        queue = MediaQueueDto.EMPTY
    )
}
