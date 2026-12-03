package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OverlayKeysTest {

    private val keys = OverlayKeys()

    @Test
    fun aPressAndReleaseIsATap() {
        assertNull(keys.onDown(forward = false, isHeld = false))
        assertEquals(OverlayKey.Tap(forward = false), keys.onUp())
    }

    @Test
    fun aHeldPressIsOneHoldAndNoTap() {
        keys.onDown(forward = true, isHeld = false)
        assertEquals(OverlayKey.Hold(forward = true), keys.onDown(forward = true, isHeld = true))
        assertNull(keys.onDown(forward = true, isHeld = true))
        assertNull(keys.onUp())
    }

    @Test
    fun aHeldRepeatWithoutItsPressIsIgnored() {
        assertNull(keys.onDown(forward = true, isHeld = true))
        assertNull(keys.onUp())
    }
}
