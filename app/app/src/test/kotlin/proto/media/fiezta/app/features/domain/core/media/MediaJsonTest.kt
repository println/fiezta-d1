package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaTrackDto

class MediaJsonTest {

    private val track = MediaTrackDto("abc", "Tiny Desk", "NPR", "https://example.invalid/a.jpg")

    @Test
    fun `the slot survives a round trip`() {
        val slot = MediaSnapshotDto("https://www.youtube.com/watch?v=abc", track, 90_000L, 212_000L, MediaQueueDto.EMPTY)

        assertEquals(slot, MediaJson.slotFromJson(MediaJson.slotToJson(slot)))
    }

    @Test
    fun `the history survives a round trip, in order`() {
        val history = listOf(
            HistoryEntryDto("https://media.example/a", track, 212_000L, 1_000L),
            HistoryEntryDto("https://media.example/b", track.copy(title = "Opening"), 0L, 2_000L)
        )

        assertEquals(history, MediaJson.historyFromJson(MediaJson.historyToJson(history)))
    }
}
