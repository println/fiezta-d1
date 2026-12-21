package proto.media.hyflex.media.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageMediaMetadata

class MediaChannelLoadingTest {

    private val states = mutableListOf<MediaState>()
    private val channel = MediaChannel(
        listOf(object : MediaListener {
            override fun onMediaStateChanged(media: MediaState) { states.add(media) }
        }),
        attributionMillis = 10_000L,
        newCommandId = { "hyflex:1" },
        clock = { 0L }
    )

    private fun playing(documentId: String) = MediaState(
        MediaPresence.VIDEO, MediaPlayback.PLAYING, 1.0, 60.0, PageMediaMetadata("a", "", "", null), emptySet(), documentId
    )

    @Test
    fun aDocumentThatStartsLoadingPublishesLoadingWithNothingElse() {
        channel.onReading(MediaState.loading("doc"))

        assertEquals(1, states.size)
        assertEquals(MediaPlayback.LOADING, states[0].playback)
        assertEquals(null, states[0].durationSeconds)
        assertEquals("", states[0].metadata.title)
    }

    @Test
    fun aLoadedDocumentWithoutMediaEndsTheLoading() {
        channel.onReading(MediaState.loading("doc"))
        channel.onReading(MediaState.none("doc"))

        assertEquals(listOf(MediaPlayback.LOADING, MediaPlayback.IDLE), states.map { it.playback })
    }

    @Test
    fun aDocumentWithoutMediaStillPublishesNothingWhenNothingWasLoading() {
        channel.onReading(MediaState.none("doc"))

        assertEquals(0, states.size)
    }

    @Test
    fun theMediaOfTheLoadedDocumentFollowsTheLoading() {
        channel.onReading(MediaState.loading("doc"))
        channel.onReading(playing("doc"))

        assertEquals(listOf(MediaPlayback.LOADING, MediaPlayback.PLAYING), states.map { it.playback })
    }
}
