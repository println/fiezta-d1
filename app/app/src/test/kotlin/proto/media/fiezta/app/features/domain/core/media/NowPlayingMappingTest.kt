package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.daybreak.dto.CapabilitiesDto
import proto.media.daybreak.dto.MediaAction
import proto.media.daybreak.dto.MediaProgressDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaStateDto.Playback
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.fiezta.player.NowPlaying

class NowPlayingMappingTest {

    private val playing = MediaStateDto.EMPTY.copy(
        playback = Playback.PLAYING,
        track = MediaTrackDto(identity = "abc", title = "Tiny Desk", artist = "NPR", artworkUrl = "https://example.invalid/a.jpg"),
        progress = MediaProgressDto(positionMillis = 90_000L, durationMillis = 212_000L, speed = 1f, updatedAtMillis = 5_000L),
        capabilities = CapabilitiesDto(setOf(MediaAction.PAUSE, MediaAction.SEEK_TO, MediaAction.SKIP_TO_QUEUE_ITEM))
    )

    @Test
    fun `the track and its timeline reach the player as they are`() {
        val shown = NowPlayingMapping.toNowPlaying(playing)

        assertEquals(NowPlaying.State.PLAYING, shown.state)
        assertEquals("Tiny Desk", shown.title)
        assertEquals("NPR", shown.artist)
        assertEquals("https://example.invalid/a.jpg", shown.artworkUrl)
        assertEquals(212_000L, shown.durationMillis)
        assertEquals(90_000L, shown.positionMillis)
        assertEquals(1f, shown.speed)
        assertEquals(5_000L, shown.updatedAtMillis)
    }

    @Test
    fun `buffering and the error reach the player`() {
        val shown = NowPlayingMapping.toNowPlaying(playing.copy(playback = Playback.BUFFERING, error = "load failed"))

        assertEquals(NowPlaying.State.BUFFERING, shown.state)
        assertEquals("load failed", shown.errorMessage)
    }

    @Test
    fun `the actions reach the player as they are`() {
        assertEquals(
            setOf(NowPlaying.Action.PAUSE, NowPlaying.Action.SEEK_TO, NowPlaying.Action.SKIP_TO_QUEUE_ITEM),
            NowPlayingMapping.toNowPlaying(playing).actions
        )
    }

    @Test
    fun `the queue reaches the player around the current item`() {
        val entries = (0L until 60L).map { QueueEntryDto(it, "t$it", "s$it", "a$it", "u$it") }
        val state = playing.copy(queue = MediaQueueDto("Mix", entries, cursor = 40, shape = QueueShape.LIST))

        val queue = NowPlayingMapping.toNowPlaying(state).queue

        assertEquals("Mix", queue.title)
        assertEquals(NowPlaying.QueueEntry(15L, "t15", "s15", "a15"), queue.entries.first())
        assertEquals(40L, queue.entries[queue.currentIndex].id)
    }

    @Test
    fun `nothing played yet is nothing on the card`() {
        val shown = NowPlayingMapping.toNowPlaying(MediaStateDto.EMPTY)

        assertEquals(NowPlaying.State.NONE, shown.state)
        assertEquals("", shown.title)
    }
}
