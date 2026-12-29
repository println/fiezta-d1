package proto.media.fiezta.browser.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PluginTrackTest {

    @Test
    fun `the plugin track is read from its json`() {
        val track = PluginTrackJson.parse("""{"url":"https://m.youtube.com/watch?v=B","title":"Track B","artist":"Author B","artwork":"art.jpg","ad":true}""")

        assertEquals(PluginTrack("https://m.youtube.com/watch?v=B", "Track B", "Author B", "art.jpg", ad = true), track)
    }

    @Test
    fun `no track from the plugin is null`() {
        assertNull(PluginTrackJson.parse("null"))
        assertNull(PluginTrackJson.parse("""{"url":"https://x","title":""}"""))
    }
}
