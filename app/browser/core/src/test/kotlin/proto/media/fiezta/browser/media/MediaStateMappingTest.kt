package proto.media.fiezta.browser.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import proto.media.hyflex.api.MediaAction
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageMediaMetadata

class MediaStateMappingTest {

    private val video = MediaState(
        presence = MediaPresence.VIDEO,
        playback = MediaPlayback.PLAYING,
        positionSeconds = 90.0,
        durationSeconds = 212.0,
        metadata = PageMediaMetadata("Tiny Desk", "NPR", "", "https://example.invalid/a.jpg"),
        actions = setOf(MediaAction.PLAY, MediaAction.NEXT_TRACK),
        documentId = "doc"
    )

    private fun mapped(state: MediaState, pageUrl: String?) = MediaStateMapping.toBrowserState(state, pageUrl)!!

    @Test
    fun `a playing video reaches the app with its metadata, timeline and address`() {
        val state = mapped(video, "https://www.youtube.com/watch?v=abc")

        assertTrue(state.playing)
        assertEquals(90.0, state.positionSeconds, 0.0)
        assertEquals(212.0, state.durationSeconds, 0.0)
        assertEquals("Tiny Desk", state.title)
        assertEquals("NPR", state.artist)
        assertEquals("https://example.invalid/a.jpg", state.artworkUrl)
        assertEquals("https://www.youtube.com/watch?v=abc", state.mediaUri)
    }

    @Test
    fun `when the next reading comes reaches the app`() {
        val state = mapped(video.copy(nextSample = 0.5), null)

        assertEquals(0.5, state.nextSample, 0.0)
    }

    @Test
    fun `skipping follows the actions the page registered`() {
        val state = mapped(video, null)

        assertTrue(state.canSkipNext)
        assertFalse(state.canSkipPrevious)
    }

    @Test
    fun `buffering still counts as playing`() {
        assertTrue(mapped(video.copy(playback = MediaPlayback.BUFFERING), null).playing)
    }

    @Test
    fun `a live stream has no duration`() {
        assertEquals(0.0, mapped(video.copy(durationSeconds = null), null).durationSeconds, 0.0)
    }

    @Test
    fun `a page without media is not media`() {
        assertNull(MediaStateMapping.toBrowserState(MediaState.none("doc"), "https://news.example/story"))
    }

    @Test
    fun `media that leaves the page is reported once as paused`() {
        val playing = mapped(video, "https://www.youtube.com/watch?v=abc")

        assertEquals(playing.copy(playing = false), MediaStateMapping.toReport(playing, null))
        assertNull(MediaStateMapping.toReport(null, null))
    }
}
