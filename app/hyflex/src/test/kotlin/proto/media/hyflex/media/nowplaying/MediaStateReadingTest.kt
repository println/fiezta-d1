package proto.media.hyflex.media.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import proto.media.hyflex.api.MediaAction
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState

class MediaStateReadingTest {

    private fun reading(
        presence: String = "video",
        playback: String = "playing",
        position: Double = 12.5,
        duration: Double = 60.0,
        title: String? = "Song",
        artwork: String? = "https://site/art.png",
        actions: String? = "play,pause,nexttrack"
    ) = MediaStateReading("doc", presence, playback, position, duration, title, "Band", "", artwork, actions)

    @Test
    fun readingBecomesTheStateTheAppSees() {
        val state = reading().toState()
        assertEquals(MediaPresence.VIDEO, state.presence)
        assertEquals(MediaPlayback.PLAYING, state.playback)
        assertEquals(12.5, state.positionSeconds, 0.0)
        assertEquals(60.0, state.durationSeconds!!, 0.0)
        assertEquals("Song", state.metadata.title)
        assertEquals("https://site/art.png", state.metadata.artworkUrl)
        assertEquals(setOf(MediaAction.PLAY, MediaAction.PAUSE, MediaAction.NEXT_TRACK), state.actions)
    }

    @Test
    fun pageWithoutMediaIsTheEmptyStateOfItsDocument() {
        assertEquals(MediaState.none("doc"), reading(presence = "none").toState())
    }

    @Test
    fun liveStreamHasNoDuration() {
        assertNull(reading(duration = Double.POSITIVE_INFINITY).toState().durationSeconds)
        assertNull(reading(duration = Double.NaN).toState().durationSeconds)
    }

    @Test
    fun unknownValuesAreIgnoredInsteadOfFailing() {
        val state = reading(playback = "rewinding", actions = "play,dance", artwork = " ").toState()
        assertEquals(MediaPlayback.IDLE, state.playback)
        assertEquals(setOf(MediaAction.PLAY), state.actions)
        assertNull(state.metadata.artworkUrl)
    }

    @Test
    fun positionIsNeverNegative() {
        assertEquals(0.0, reading(position = -3.0).toState().positionSeconds, 0.0)
    }
}
