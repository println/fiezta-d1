package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.fiezta.browser.media.BrowserMediaState

class MediaReadingMappingTest {

    private val playing = BrowserMediaState(
        playing = true,
        positionSeconds = 90.0,
        durationSeconds = 212.0,
        title = "Tiny Desk",
        artist = "NPR",
        artworkUrl = "https://example.invalid/a.jpg",
        canSkipNext = true,
        canSkipPrevious = false,
        mediaUri = "https://www.youtube.com/watch?v=abc"
    )

    @Test
    fun `what the browser plays becomes a Daybreak reading`() {
        val reading = MediaReadingMapping.toReading(playing)

        assertTrue(reading.playing)
        assertEquals(1.0, reading.playbackRate, 0.0)
        assertEquals(90.0, reading.positionSeconds, 0.0)
        assertEquals("Tiny Desk", reading.title)
        assertEquals("https://www.youtube.com/watch?v=abc", reading.mediaUri)
        assertTrue(reading.canSkipNext)
        assertFalse(reading.canSkipPrevious)
    }

    @Test
    fun `the reading keeps when the next one comes`() {
        val reading = MediaReadingMapping.toReading(playing.copy(nextSample = 0.5))

        assertEquals(0.5, reading.nextSample, 0.0)
    }

    @Test
    fun `a paused track does not move`() {
        assertEquals(0.0, MediaReadingMapping.toReading(playing.copy(playing = false)).playbackRate, 0.0)
    }}
