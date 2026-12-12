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
            """{"filters":[],"compressor":{"threshold":-24,"ratio":3},"gain":1.3,"delay":0,"effect":null}""",
            AudioMode.STANDARD.chainJson()
        )
    }

    @Test
    fun `voice lifts the speech band`() {
        val chain = AudioMode.VOICE.chainJson()!!
        assertTrue(chain.contains(""""type":"peaking","frequency":3000.0,"gain":3.0"""))
    }

    @Test
    fun `harman follows its target curve with bass up and treble gently down`() {
        val chain = AudioMode.HARMAN.chainJson()!!
        assertTrue(chain.contains(""""type":"lowshelf","frequency":105.0,"gain":6.0"""))
        assertTrue(chain.contains(""""type":"highshelf","frequency":2500.0,"gain":-2.0"""))
        assertTrue(chain.contains(""""gain":1.0,"""))
    }

    @Test
    fun `travel follows the bose sound with bass up and mids and treble down`() {
        val chain = AudioMode.TRAVEL.chainJson()!!
        assertTrue(chain.contains(""""type":"lowshelf","frequency":100.0,"gain":5.0"""))
        assertTrue(chain.contains(""""type":"peaking","frequency":1000.0,"gain":-2.0"""))
        assertTrue(chain.contains(""""type":"highshelf","frequency":6000.0,"gain":-2.0"""))
    }

    @Test
    fun `bass is boosted without extra gain so it does not clip`() {
        val chain = AudioMode.BASS.chainJson()!!
        assertTrue(chain.contains(""""type":"lowshelf""""))
        assertTrue(chain.contains(""""gain":1.0,"""))
        assertFalse(chain.contains(""""compressor":null"""))
    }

    @Test
    fun `an unknown stored mode falls back to the default`() {
        assertEquals(AudioMode.STANDARD, AudioMode.parse("loud"))
        assertEquals(AudioMode.LOUDNESS, AudioMode.parse("loudness"))
    }

    @Test
    fun `a delay keeps the chain even with the sound mode off`() {
        assertEquals("""{"filters":[],"compressor":null,"gain":1.0,"delay":150,"effect":null}""", AudioMode.OFF.chainJson(150))
    }

    @Test
    fun `the delay is capped at its maximum`() {
        assertTrue(AudioMode.STANDARD.chainJson(5000)!!.contains(""""delay":500,"""))
    }

    @Test
    fun `an effect keeps the chain even with the sound mode off`() {
        assertEquals(
            """{"filters":[],"compressor":null,"gain":1.0,"delay":0,"effect":"wide"}""",
            AudioMode.OFF.chainJson(effect = AudioEffect.WIDE)
        )
    }

    @Test
    fun `night mode levels harder than the standard mode`() {
        assertTrue(AudioMode.NIGHT.chainJson()!!.contains(""""compressor":{"threshold":-40,"ratio":8}"""))
    }

    @Test
    fun `every sound mode has its own stored value`() {
        assertEquals(AudioMode.entries.size, AudioMode.entries.map { it.value }.toSet().size)
        AudioMode.entries.forEach { assertEquals(it, AudioMode.parse(it.value)) }
    }

    @Test
    fun `an unknown stored effect falls back to none`() {
        assertEquals(AudioEffect.NONE, AudioEffect.parse("echo"))
        assertEquals(AudioEffect.HALL, AudioEffect.parse("hall"))
    }
}
