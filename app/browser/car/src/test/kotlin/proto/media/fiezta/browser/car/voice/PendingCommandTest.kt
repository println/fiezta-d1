package proto.media.fiezta.browser.car.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingCommandTest {

    private val pending = PendingCommand()

    @Test
    fun aHeldCommandIsTakenOnce() {
        pending.hold(VoiceCommand.FULL_SCREEN)
        assertTrue(pending.isHeld)
        assertEquals(VoiceCommand.FULL_SCREEN, pending.take())
        assertNull(pending.take())
        assertFalse(pending.isHeld)
    }

    @Test
    fun theLatestCommandReplacesTheOneWaiting() {
        pending.hold(VoiceCommand.BACK)
        pending.hold(VoiceCommand.HOME)
        assertEquals(VoiceCommand.HOME, pending.take())
    }

    @Test
    fun aClearedCommandIsNotRun() {
        pending.hold(VoiceCommand.FULL_SCREEN)
        pending.clear()
        assertFalse(pending.isHeld)
        assertNull(pending.take())
    }
}
