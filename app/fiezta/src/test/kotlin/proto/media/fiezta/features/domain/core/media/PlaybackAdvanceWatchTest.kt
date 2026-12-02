package proto.media.fiezta.features.domain.core.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAdvanceWatchTest {

    private val watch = PlaybackAdvanceWatch()

    @Test
    fun `every reading that moves the playing track forward counts`() {
        assertFalse(watch.advanced("a", playing = true, positionMillis = 0))
        assertTrue(watch.advanced("a", playing = true, positionMillis = 900))
        assertTrue(watch.advanced("a", playing = true, positionMillis = 1900))
    }

    @Test
    fun `playing without moving does not count`() {
        watch.advanced("a", playing = true, positionMillis = 500)

        assertFalse(watch.advanced("a", playing = true, positionMillis = 500))
    }

    @Test
    fun `a pause starts over, so the first reading after it does not count`() {
        watch.advanced("a", playing = true, positionMillis = 0)
        watch.advanced("a", playing = false, positionMillis = 300)

        assertFalse(watch.advanced("a", playing = true, positionMillis = 300))
        assertTrue(watch.advanced("a", playing = true, positionMillis = 1300))
    }

    @Test
    fun `a new track is compared only with itself`() {
        watch.advanced("a", playing = true, positionMillis = 90_000)

        assertFalse(watch.advanced("b", playing = true, positionMillis = 0))
        assertTrue(watch.advanced("b", playing = true, positionMillis = 1000))
    }

    @Test
    fun `seeking back does not count`() {
        watch.advanced("a", playing = true, positionMillis = 50_000)

        assertFalse(watch.advanced("a", playing = true, positionMillis = 10_000))
    }

    @Test
    fun `a declined track stops counting until the next track`() {
        watch.advanced("a", playing = true, positionMillis = 1000)
        watch.declineCurrentTrack()

        assertFalse(watch.advanced("a", playing = true, positionMillis = 2000))
        assertFalse(watch.advanced("b", playing = true, positionMillis = 0))
        assertTrue(watch.advanced("b", playing = true, positionMillis = 1000))
    }

    @Test
    fun `clearing the decline counts the same track again`() {
        watch.advanced("a", playing = true, positionMillis = 1000)
        watch.declineCurrentTrack()
        watch.clearDecline()

        assertTrue(watch.advanced("a", playing = true, positionMillis = 2000))
    }
}
