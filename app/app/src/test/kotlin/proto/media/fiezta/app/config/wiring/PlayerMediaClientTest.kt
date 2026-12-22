package proto.media.fiezta.app.config.wiring

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.dto.MediaStateDto

class PlayerMediaClientTest {

    private class RecordingHandle : ClientHandle {
        val sent = mutableListOf<String>()
        override val state = MediaStateDto.EMPTY
        override fun play(commandId: String) { sent += "play" }
        override fun pause(commandId: String) { sent += "pause" }
        override fun stop(commandId: String) { sent += "stop" }
        override fun skipToNext(commandId: String) { sent += "next" }
        override fun skipToPrevious(commandId: String) { sent += "previous" }
        override fun fastForward(commandId: String) { sent += "fastForward" }
        override fun rewind(commandId: String) { sent += "rewind" }
        override fun seekTo(positionMillis: Long, commandId: String) { sent += "seekTo $positionMillis" }
        override fun skipToQueueItem(id: Long, commandId: String) { sent += "queue $id" }
        override fun open(uri: String, commandId: String) { sent += "open $uri" }
    }

    private val handle = RecordingHandle()
    private val searches = mutableListOf<String>()
    private val client = PlayerMediaClient(ContextWrapper(null)) { searches += it }

    @Before
    fun connect() = client.onConnected(handle)

    @Test
    fun `transport commands go to the media server`() {
        client.onPlay("test")
        client.onPause("test")
        client.onSkipToNext("test")
        client.onSkipToPrevious("test")
        client.onSeekTo(42_000, "test")

        assertEquals(listOf("play", "pause", "next", "previous", "seekTo 42000"), handle.sent)
    }

    @Test
    fun `a voice search goes to the search port, not to the server`() {
        client.onPlayFromSearch("o rappa", "test")

        assertEquals(listOf("o rappa"), searches)
        assertEquals(emptyList<String>(), handle.sent)
    }

    @Test
    fun `a history item opens its uri`() {
        client.onPlayFromLibrary("history:https://youtube.com/watch?v=1", "test")

        assertEquals(listOf("open https://youtube.com/watch?v=1"), handle.sent)
    }

    @Test
    fun `the now playing item plays`() {
        client.onPlayFromLibrary("now", "test")

        assertEquals(listOf("play"), handle.sent)
    }

    @Test
    fun `an unknown library item sends nothing`() {
        client.onPlayFromLibrary("nonsense", "test")

        assertEquals(emptyList<String>(), handle.sent)
    }
}
