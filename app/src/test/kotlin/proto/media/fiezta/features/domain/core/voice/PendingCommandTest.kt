package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingCommandTest {

    private val pending = PendingCommand(maxAgeMillis = 15_000)

    @Test
    fun aHeldCommandIsTakenOnceWhileFresh() {
        pending.hold(VoiceCommand.FULL_SCREEN, now = 1_000)
        assertTrue(pending.isHeld)
        assertEquals(VoiceCommand.FULL_SCREEN, pending.take(now = 3_000))
        assertNull(pending.take(now = 3_000))
        assertFalse(pending.isHeld)
    }

    @Test
    fun aStaleCommandIsNotRun() {
        pending.hold(VoiceCommand.RELOAD, now = 0)
        assertNull(pending.take(now = 15_001))
    }

    @Test
    fun theLatestCommandReplacesTheOneWaiting() {
        pending.hold(VoiceCommand.RELOAD, now = 0)
        pending.hold(VoiceCommand.HOME, now = 100)
        assertEquals(VoiceCommand.HOME, pending.take(now = 200))
    }

    @Test
    fun onlyAStaleCommandIsDropped() {
        pending.hold(VoiceCommand.FULL_SCREEN, now = 0)
        assertFalse(pending.dropIfStale(now = 15_000))
        assertTrue(pending.dropIfStale(now = 15_001))
        assertFalse(pending.isHeld)
        assertFalse(pending.dropIfStale(now = 20_000))
    }
}
