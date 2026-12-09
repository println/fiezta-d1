package proto.media.fiezta.browser.enhancements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEnhancementTest {

    private fun gain(matrix: FloatArray, channel: Int) = matrix[channel * 5 + channel]

    @Test
    fun `the original video with neutral temperature by day needs no filter`() {
        assertNull(VideoEnhancement.colorMatrix(VideoLook.OFF, 0, false))
    }

    @Test
    fun `every look but off changes the picture`() {
        VideoLook.entries.filter { it != VideoLook.OFF }.forEach {
            assertNotNull(it.name, VideoEnhancement.colorMatrix(it, 0, false))
        }
    }

    @Test
    fun `a warmer screen raises red and lowers blue`() {
        val warm = VideoEnhancement.colorMatrix(VideoLook.OFF, 5, false)!!
        assertEquals(1.1f, gain(warm, 0), 0.0001f)
        assertEquals(1f, gain(warm, 1), 0.0001f)
        assertEquals(0.9f, gain(warm, 2), 0.0001f)
    }

    @Test
    fun `temperature beyond the range is clamped`() {
        assertEquals(
            VideoEnhancement.colorMatrix(VideoLook.OFF, -5, false)!!.toList(),
            VideoEnhancement.colorMatrix(VideoLook.OFF, -40, false)!!.toList()
        )
    }

    @Test
    fun `night dims whatever look is chosen`() {
        val day = VideoEnhancement.colorMatrix(VideoLook.VIVID, 0, false)!!
        val night = VideoEnhancement.colorMatrix(VideoLook.VIVID, 0, true)!!
        (0 until 3).forEach { assertEquals(gain(day, it) * 0.85f, gain(night, it), 0.0001f) }
    }

    @Test
    fun `contrast keeps mid grey in place`() {
        val contrast = ColorMatrix.contrast(1.5f).values()
        assertEquals(0.5f, 0.5f * contrast[0] + contrast[4], 0.0001f)
    }

    @Test
    fun `an unknown stored look falls back to the default`() {
        assertEquals(VideoLook.VIVID, VideoLook.parse("sepia"))
        assertEquals(VideoLook.VIVID, VideoLook.parse(null))
        assertTrue(VideoLook.parse("cinema") == VideoLook.CINEMA)
    }
}
