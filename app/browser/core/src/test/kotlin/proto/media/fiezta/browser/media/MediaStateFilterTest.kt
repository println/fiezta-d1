package proto.media.fiezta.browser.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaStateFilterTest {

    private val urlA = "https://m.youtube.com/watch?v=A"
    private val urlB = "https://m.youtube.com/watch?v=B"
    private val filter = MediaStateFilter()
    private val trackA = PluginTrack(urlA, "Track A", "Author A", "a.jpg")
    private val trackB = PluginTrack(urlB, "Track B", "Author B", "b.jpg")

    private fun page(url: String = urlB, playing: Boolean = true, buffering: Boolean = false, title: String = "", duration: Double = 0.0) = BrowserMediaState(
        playing = playing,
        positionSeconds = 3.0,
        durationSeconds = duration,
        title = title,
        artist = "m.youtube.com",
        artworkUrl = "",
        canSkipNext = false,
        canSkipPrevious = false,
        mediaUri = url,
        buffering = buffering
    )

    private fun playingTrackA() {
        filter.onPluginTrack(trackA)
        filter.onPage(page(urlA, title = "Track A", duration = 239.0))
    }

    @Test
    fun `a track change by the page buffers and discards everything until the track plays`() {
        playingTrackA()

        val buffering = filter.onPage(page(urlB, title = "", duration = 239.0))!!
        val discarded = listOf(
            filter.onPage(page(urlB, playing = false, title = "Track A")),
            filter.onPage(page(urlB, playing = false, title = "Gemini ad")),
            filter.onPage(page(urlB, buffering = true, title = "Gemini ad")),
            filter.onPage(page(urlB, playing = false, title = "Churrasco ad", duration = 15.0)),
            filter.onPage(page(urlB, title = "Churrasco ad", duration = 15.0))
        )
        val named = filter.onPluginTrack(trackB.copy(ad = true))!!
        filter.onPluginTrack(trackB)
        val playing = filter.onPage(page(urlB, title = "Track B", duration = 195.0))!!

        assertEquals(true, buffering.buffering)
        assertEquals("", buffering.title)
        assertEquals(listOf(null, null, null, null, null), discarded)
        assertEquals(true, named.buffering)
        assertEquals("Track B", named.title)
        assertEquals(false, playing.buffering)
        assertEquals("Track B", playing.title)
        assertEquals(195.0, playing.durationSeconds, 0.0)
    }

    @Test
    fun `an ad on the playing track buffers until the plugin confirms the track again`() {
        filter.onPluginTrack(trackB)
        filter.onPage(page(title = "Track B", duration = 200.0))

        val buffering = filter.onPluginTrack(trackB.copy(ad = true))!!
        val discarded = filter.onPage(page(title = "Ad", duration = 15.0))
        filter.onPluginTrack(trackB)
        val playing = filter.onPage(page(title = "Track B", duration = 200.0))!!

        assertEquals(true, buffering.buffering)
        assertNull(discarded)
        assertEquals(false, playing.buffering)
    }

    @Test
    fun `opening with nothing published buffers at the requested url`() {
        val buffering = filter.onTrackRequested(urlB)!!

        assertEquals(true, buffering.buffering)
        assertEquals(urlB, buffering.mediaUri)
        assertNull(filter.onPage(page(playing = false, title = "Old")))
    }

    @Test
    fun `next does not take the old track still playing for the new one`() {
        playingTrackA()

        filter.onTrackRequested()

        assertNull(filter.onPage(page(urlA, title = "Track A", duration = 239.0)))
        assertEquals(true, filter.published!!.buffering)
    }

    @Test
    fun `a user pause leaves buffering`() {
        filter.onPage(page(buffering = true))

        filter.onPauseRequested()
        val paused = filter.onPage(page(playing = false, title = "Song"))!!

        assertEquals(false, paused.buffering)
        assertEquals(false, paused.playing)
    }

    @Test
    fun `without a plugin the media plays as soon as the page plays`() {
        filter.onPage(page(buffering = true))

        assertEquals(false, filter.onPage(page(title = "Song"))!!.buffering)
    }

    @Test
    fun `media leaving the page reports the last state paused`() {
        filter.onPage(page(title = "Song"))

        val left = filter.onPage(null)!!

        assertEquals(false, left.playing)
        assertNull(filter.published)
        assertNull(filter.onPage(null))
    }

    @Test
    fun `a plugin track that changes nothing publishes nothing`() {
        filter.onPluginTrack(trackB)

        assertNull(filter.onPluginTrack(trackB))
    }
}
