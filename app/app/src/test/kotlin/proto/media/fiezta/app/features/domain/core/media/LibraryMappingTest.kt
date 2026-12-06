package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.fiezta.app.features.domain.core.media.LibraryMapping.Pick

class LibraryMappingTest {

    private fun entry(uri: String) =
        HistoryEntryDto(uri, MediaTrackDto(uri, "Song $uri", "artist", "art"), durationMillis = 1_000, playedAtMillis = 0)

    private fun queue(shape: QueueShape) =
        MediaQueueDto("q", listOf(QueueEntryDto(7, "Seven", "sub", "icon")), cursor = 0, shape = shape)

    @Test
    fun `history shows each uri once, newest play first, and only the recent ones`() {
        val history = listOf(entry("b"), entry("a"), entry("b")) + (1..30).map { entry("u$it") }
        val shown = LibraryMapping.toLibrary(MediaStateDto.EMPTY.copy(history = history)).history

        assertEquals(LibraryMapping.RECENT_ITEMS, shown.size)
        assertEquals(listOf("Song b", "Song a"), shown.take(2).map { it.title })
    }

    @Test
    fun `home shows the current track only when it has metadata`() {
        assertTrue(LibraryMapping.toLibrary(MediaStateDto.EMPTY).home.isEmpty())
        val track = MediaTrackDto("id", "Tiny Desk", "NPR", "art")
        assertEquals("Tiny Desk", LibraryMapping.toLibrary(MediaStateDto.EMPTY.copy(track = track)).home.single().title)
    }

    @Test
    fun `playlist shows the page queue only when it is a list`() {
        assertEquals("Seven", LibraryMapping.toLibrary(MediaStateDto.EMPTY.copy(queue = queue(QueueShape.LIST))).playlist.single().title)
        assertTrue(LibraryMapping.toLibrary(MediaStateDto.EMPTY.copy(queue = queue(QueueShape.STREAM))).playlist.isEmpty())
    }

    @Test
    fun `every item picks back what it shows`() {
        val library = LibraryMapping.toLibrary(
            MediaStateDto.EMPTY.copy(track = MediaTrackDto("id", "t", "a", ""), queue = queue(QueueShape.LIST), history = listOf(entry("https://x/y?z=1")))
        )
        assertEquals(Pick.NowPlaying, LibraryMapping.pickOf(library.home.single().id))
        assertEquals(Pick.QueueItem(7), LibraryMapping.pickOf(library.playlist.single().id))
        assertEquals(Pick.HistoryItem("https://x/y?z=1"), LibraryMapping.pickOf(library.history.single().id))
        assertEquals(null, LibraryMapping.pickOf("unknown"))
    }
}
