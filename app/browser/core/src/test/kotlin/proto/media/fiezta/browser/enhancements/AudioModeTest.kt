package proto.media.fiezta.browser.enhancements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioModeTest {

    @Test
    fun `off leaves the sound untouched`() {
        assertNull(AudioMode.OFF.chainJson())
    }

    @Test
    fun `standard only levels the volume`() {
        assertEquals(
            """{"filters":[],"compressor":{"threshold":-24,"ratio":3},"gain":1.3}""",
            AudioMode.STANDARD.chainJson()
        )
    }

    @Test
    fun `voice lifts the speech band`() {
        val chain = AudioMode.VOICE.chainJson()!!
        assertTrue(chain.contains(""""type":"peaking","frequency":2500.0,"gain":5.0"""))
    }

    @Test
    fun `bass is boosted without extra gain so it does not clip`() {
        val chain = AudioMode.BASS.chainJson()!!
        assertTrue(chain.contains(""""type":"lowshelf""""))
        assertTrue(chain.endsWith(""""gain":1.0}"""))
        assertFalse(chain.contains(""""compressor":null"""))
    }

    @Test
    fun `an unknown stored mode falls back to the default`() {
        assertEquals(AudioMode.STANDARD, AudioMode.parse("loud"))
        assertEquals(AudioMode.ROAD, AudioMode.parse("road"))
    }
}
