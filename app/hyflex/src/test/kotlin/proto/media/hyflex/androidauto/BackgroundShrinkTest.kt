package proto.media.hyflex.androidauto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.hyflex.media.playback.MediaElementEvent.*

class BackgroundShrinkTest {

    private val shrink = BackgroundShrink(playedSeconds = 1.0)

    @Test
    fun shrinksOnceTheMediaReallyPlays() {
        shrink.waitForPlayback()
        shrink.shouldShrinkOn(PLAYING, 0.0)

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 0.5))
        assertTrue(shrink.shouldShrinkOn(TIME_UPDATE, 1.0))
        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 2.0))
    }

    @Test
    fun aNewLoadStartsTheWaitAgain() {
        shrink.waitForPlayback()
        shrink.shouldShrinkOn(PLAYING, 13.0)
        shrink.shouldShrinkOn(EMPTIED, 0.0)

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 14.0))
        shrink.shouldShrinkOn(PLAYING, 0.0)
        assertTrue(shrink.shouldShrinkOn(TIME_UPDATE, 1.2))
    }

    @Test
    fun mediaAlreadyPlayingShrinksAfterItMovesForward() {
        shrink.waitForPlayback()

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 40.0))
        assertTrue(shrink.shouldShrinkOn(TIME_UPDATE, 41.0))
    }

    @Test
    fun pausedMediaNeverShrinks() {
        shrink.waitForPlayback()
        shrink.shouldShrinkOn(PLAYING, 0.0)
        shrink.shouldShrinkOn(PAUSE, 0.4)

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 5.0))
    }

    @Test
    fun nothingShrinksWithoutWaiting() {
        shrink.shouldShrinkOn(PLAYING, 0.0)

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 3.0))
    }

    @Test
    fun cancelledWaitNeverShrinks() {
        shrink.waitForPlayback()
        shrink.shouldShrinkOn(PLAYING, 0.0)
        shrink.cancel()

        assertFalse(shrink.shouldShrinkOn(TIME_UPDATE, 3.0))
    }
}
