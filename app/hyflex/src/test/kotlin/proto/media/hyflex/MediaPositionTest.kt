package proto.media.hyflex

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPositionTest {

    @Test
    fun `zero is the centre`() {
        assertEquals("50% 50%", MediaPosition.toObjectPosition(0))
    }

    @Test
    fun `positive shows the top and negative the bottom`() {
        assertEquals("50% 0%", MediaPosition.toObjectPosition(50))
        assertEquals("50% 100%", MediaPosition.toObjectPosition(-50))
        assertEquals("50% 40%", MediaPosition.toObjectPosition(10))
    }

    @Test
    fun `positions past the edges stop at the edges`() {
        assertEquals("50% 0%", MediaPosition.toObjectPosition(80))
        assertEquals("50% 100%", MediaPosition.toObjectPosition(-80))
        assertEquals(-50, MediaPosition.clamp(-80))
    }
}
