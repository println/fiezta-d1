package proto.media.daybreak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.contract.HistoryStore
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto
import proto.media.daybreak.server.MediaServer
import proto.media.daybreak.server.MediaSession

class HistoryTest {

    private val clock = TestClock()
    private val store = InMemoryHistoryStore()

    private fun server() = MediaServer(clock::read, clock::scheduleAt, historyStore = store)

    private fun MediaSession.reads(title: String, playing: Boolean = true, uri: String = "https://media.example/$title") {
        report(RendererEventDto.AvailabilityChanged(RendererAvailability.READY))
        report(RendererEventDto.Read(playingVideo(title = title, playing = playing, mediaUri = uri)))
    }

    private fun MediaSession.plays(title: String, uri: String = "https://media.example/$title") {
        reads(title, uri = uri)
        clock.advanceTo(clock.now + MediaDefaults.HISTORY_MIN_PLAY_MILLIS)
    }

    @Test
    fun `a media that plays becomes an entry with its uri, metadata and time`() {
        val server = MediaServer(clock::read, clock::scheduleAt, historyStore = store, wallClock = { 1_000L })

        server.register(FakeRenderer()).plays("Tiny Desk")

        val entry = server.history.single()
        assertEquals("https://media.example/Tiny Desk", entry.uri)
        assertEquals("Tiny Desk", entry.track.title)
        assertEquals("Artist", entry.track.artist)
        assertEquals(212_000L, entry.durationMillis)
        assertEquals(1_000L, entry.playedAtMillis)
        assertEquals(listOf(entry), store.entries)
    }

    @Test
    fun `a media that never played is not an entry`() {
        val server = server()

        server.register(FakeRenderer()).reads("Tiny Desk", playing = false)

        assertTrue(server.history.isEmpty())
    }

    @Test
    fun `pausing and playing the same media again is one entry`() {
        val server = server()
        val session = server.register(FakeRenderer())

        session.plays("Tiny Desk")
        session.reads("Tiny Desk", playing = false)
        session.plays("Tiny Desk")

        assertEquals(1, server.history.size)
    }

    @Test
    fun `the same media played again later is a new entry, newest first`() {
        val server = server()
        val session = server.register(FakeRenderer())

        session.plays("Tiny Desk")
        session.plays("Opening")
        session.plays("Tiny Desk")

        assertEquals(listOf("Tiny Desk", "Opening", "Tiny Desk"), server.history.map { it.track.title })
    }

    @Test
    fun `every client sees the history`() {
        val server = server()
        val client = RecordingClient()
        server.connect(client)

        server.register(FakeRenderer()).plays("Tiny Desk")

        assertEquals("Tiny Desk", client.last.history.single().track.title)
    }

    @Test
    fun `the history survives closing the app`() {
        server().register(FakeRenderer()).plays("Tiny Desk")

        assertEquals("Tiny Desk", server().history.single().track.title)
    }

    @Test
    fun `a media that plays for less than the minimum is not an entry`() {
        val server = server()
        val session = server.register(FakeRenderer())

        session.reads("Ad", uri = "https://media.example/song")
        clock.advanceTo(clock.now + MediaDefaults.HISTORY_MIN_PLAY_MILLIS - 1)
        session.reads("Opening")
        clock.advanceTo(clock.now + MediaDefaults.HISTORY_MIN_PLAY_MILLIS - 1)

        assertTrue(server.history.isEmpty())
    }

    @Test
    fun `the entry keeps the metadata the page shows once the minimum is reached`() {
        val server = server()
        val session = server.register(FakeRenderer())

        session.reads("Ad", uri = "https://media.example/song")
        session.plays("Song", uri = "https://media.example/song")

        assertEquals(listOf("Song"), server.history.map { it.track.title })
    }

    @Test
    fun `entries older than 90 days are dropped`() {
        store.entries += entry("Old", playedAtMillis = 0L)
        store.entries += entry("Recent", playedAtMillis = 10L)
        val server = MediaServer(clock::read, clock::scheduleAt, historyStore = store, wallClock = { MediaDefaults.HISTORY_RETENTION_MILLIS + 5L })

        assertEquals(listOf("Recent"), server.history.map { it.track.title })
        assertEquals(listOf("Recent"), store.entries.map { it.track.title })
    }

    @Test
    fun `picking an entry has the renderer open its uri`() {
        val server = server()
        val renderer = FakeRenderer()
        server.register(renderer).reads("Tiny Desk")

        server.connect(RecordingClient()).open("https://media.example/Opening")

        assertEquals(MediaCommandDto.Open("https://media.example/Opening", 0L), renderer.commands.last())
    }

    @Test
    fun `a history store that fails does not stop playback`() {
        val log = RecordingLog()
        val broken = object : HistoryStore {
            override fun load(): List<HistoryEntryDto> = throw IllegalStateException("corrupt")
            override fun append(entry: HistoryEntryDto) = throw IllegalStateException("disk full")
            override fun removeOlderThan(playedAtMillis: Long) = Unit
        }
        val server = MediaServer(clock::read, clock::scheduleAt, historyStore = broken, log = log)

        server.register(FakeRenderer()).plays("Tiny Desk")

        assertEquals("Tiny Desk", server.state.track.title)
        assertEquals(1, server.history.size)
        assertTrue(log.errors.any { it.first == "could not restore the history" })
        assertTrue(log.errors.any { it.first == "could not record Tiny Desk in the history" })
    }

    private fun entry(title: String, playedAtMillis: Long) = HistoryEntryDto(
        uri = "https://media.example/$title",
        track = MediaTrackDto.EMPTY.copy(title = title),
        durationMillis = 0L,
        playedAtMillis = playedAtMillis
    )
}
