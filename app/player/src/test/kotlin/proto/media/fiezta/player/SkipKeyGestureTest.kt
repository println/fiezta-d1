package proto.media.fiezta.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import proto.media.fiezta.player.SkipKeyGesture.Command

class SkipKeyGestureTest {

    private val gesture = SkipKeyGesture()

    @Test
    fun `a tap skips only when the key is released`() {
        assertNull(gesture.onDown(forward = true, repeated = false))
        assertEquals(Command.SKIP_TO_NEXT, gesture.onUp(forward = true))
    }

    @Test
    fun `a tap on previous skips back`() {
        gesture.onDown(forward = false, repeated = false)
        assertEquals(Command.SKIP_TO_PREVIOUS, gesture.onUp(forward = false))
    }

    @Test
    fun `holding next fast forwards once and does not skip on release`() {
        gesture.onDown(forward = true, repeated = false)
        assertEquals(Command.FAST_FORWARD, gesture.onDown(forward = true, repeated = true))
        assertNull(gesture.onDown(forward = true, repeated = true))
        assertNull(gesture.onUp(forward = true))
    }

    @Test
    fun `a key still held keeps seeking until it is released`() {
        gesture.onDown(forward = true, repeated = false)
        gesture.onDown(forward = true, repeated = true)
        assertEquals(Command.FAST_FORWARD, gesture.onStillHeld())
        assertEquals(Command.FAST_FORWARD, gesture.onStillHeld())
        gesture.onUp(forward = true)
        assertNull(gesture.onStillHeld())
    }

    @Test
    fun `a tap is not a hold`() {
        gesture.onDown(forward = false, repeated = false)
        assertNull(gesture.onStillHeld())
    }

    @Test
    fun `holding previous rewinds`() {
        gesture.onDown(forward = false, repeated = false)
        assertEquals(Command.REWIND, gesture.onDown(forward = false, repeated = true))
    }

    @Test
    fun `a repeat or release without a first press does nothing`() {
        assertNull(gesture.onDown(forward = true, repeated = true))
        assertNull(gesture.onUp(forward = true))
    }

    @Test
    fun `a new press after a hold can tap again`() {
        gesture.onDown(forward = true, repeated = false)
        gesture.onDown(forward = true, repeated = true)
        gesture.onUp(forward = true)
        gesture.onDown(forward = true, repeated = false)
        assertEquals(Command.SKIP_TO_NEXT, gesture.onUp(forward = true))
    }
}
