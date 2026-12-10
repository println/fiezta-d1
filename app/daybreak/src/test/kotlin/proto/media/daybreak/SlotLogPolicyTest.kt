package proto.media.daybreak.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaTrackDto

class SlotLogPolicyTest {

    private fun slot(uri: String = "a", positionMillis: Long) =
        MediaSnapshotDto(uri, MediaTrackDto.EMPTY, positionMillis, 600_000, MediaQueueDto.EMPTY)

    @Test
    fun `the first slot and a new track are logged`() {
        assertTrue(SlotLogPolicy.isWorthLogging(null, slot(positionMillis = 0)))
        assertTrue(SlotLogPolicy.isWorthLogging(slot("a", 10_000), slot("b", 10_000)))
    }

    @Test
    fun `small steps forward are not logged until 30 seconds have passed`() {
        assertFalse(SlotLogPolicy.isWorthLogging(slot(positionMillis = 10_000), slot(positionMillis = 39_000)))
        assertTrue(SlotLogPolicy.isWorthLogging(slot(positionMillis = 10_000), slot(positionMillis = 40_000)))
    }

    @Test
    fun `a jump back of 5 seconds or more is logged`() {
        assertTrue(SlotLogPolicy.isWorthLogging(slot(positionMillis = 120_000), slot(positionMillis = 0)))
        assertFalse(SlotLogPolicy.isWorthLogging(slot(positionMillis = 120_000), slot(positionMillis = 118_000)))
    }
}
