package proto.media.fiezta.app.config.wiring

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.contract.MediaClient
import proto.media.daybreak.contract.SlotStore
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaEventDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.server.MediaServer
import proto.media.fiezta.browser.media.BrowserMediaListener
import proto.media.fiezta.browser.media.BrowserMediaQueue
import proto.media.fiezta.browser.media.BrowserMediaState
import proto.media.fiezta.browser.media.BrowserQueueListener

class BrowserMediaRendererTest {

    private class RecordingPlayback : MediaPlayback {
        val sent = mutableListOf<String>()
        var listener: BrowserMediaListener? = null
        override fun play(commandId: String) { sent += "play" }
        override fun pause(commandId: String) { sent += "pause" }
        override fun stop(commandId: String) { sent += "stop" }
        override fun next(commandId: String) { sent += "next" }
        override fun previous(commandId: String) { sent += "previous" }
        override fun seekTo(positionMillis: Long, commandId: String) { sent += "seekTo $positionMillis" }
        override fun seekBy(seconds: Int, commandId: String) { sent += "seekBy $seconds" }
        override fun open(uri: String, positionMillis: Long, commandId: String) { sent += "open $uri $positionMillis" }
        override fun addListener(listener: BrowserMediaListener) { this.listener = listener }
        override fun removeListener(listener: BrowserMediaListener) { this.listener = null }
        override var queue = BrowserMediaQueue.EMPTY
        var queueListener: BrowserQueueListener? = null
        override fun addQueueListener(listener: BrowserQueueListener) { queueListener = listener }
        override fun removeQueueListener(listener: BrowserQueueListener) { queueListener = null }
    }

    private class SavedSlot(private var slot: MediaSnapshotDto?) : SlotStore {
        override fun load() = slot
        override fun save(snapshot: MediaSnapshotDto) { slot = snapshot }
        override fun clear() { slot = null }
    }

    private class Client : MediaClient {
        lateinit var handle: ClientHandle
        override fun onConnected(handle: ClientHandle) { this.handle = handle }
        override fun onEvent(event: MediaEventDto) = Unit
    }

    private val playback = RecordingPlayback()
    private var obtained = 0

    private fun rendererWith(slot: MediaSnapshotDto? = null): Pair<BrowserMediaRenderer, Client> {
        val server = MediaServer(clock = { 0L }, scheduleAt = { _, _ -> }, slotStore = SavedSlot(slot))
        val renderer = BrowserMediaRenderer(server) { obtained++; playback }
        return renderer to Client().also { server.connect(it) }
    }

    private fun slot(positionMillis: Long, durationMillis: Long) =
        MediaSnapshotDto(VIDEO, MediaTrackDto.EMPTY, positionMillis, durationMillis, MediaQueueDto.EMPTY)

    private fun playing() = BrowserMediaState(
        playing = true, positionSeconds = 5.0, durationSeconds = 60.0, title = "song", artist = "band",
        artworkUrl = "", canSkipNext = false, canSkipPrevious = false, mediaUri = VIDEO
    )

    @Test
    fun `a command with no browser obtains one and runs on it`() {
        val (renderer, _) = rendererWith()

        renderer.execute(MediaCommandDto.Play, "test")

        assertEquals(1, obtained)
        assertEquals(listOf("play"), playback.sent)
    }

    @Test
    fun `fast forward and rewind step ten seconds`() {
        val (renderer, _) = rendererWith()
        renderer.attach(playback)

        renderer.execute(MediaCommandDto.FastForward, "test")
        renderer.execute(MediaCommandDto.Rewind, "test")

        assertEquals(listOf("seekBy 10", "seekBy -10"), playback.sent)
    }

    @Test
    fun `an interrupted slot resumes from its position on attach`() {
        val (renderer, _) = rendererWith(slot(positionMillis = 30_000, durationMillis = 60_000))

        renderer.attach(playback)

        assertEquals(listOf("open $VIDEO 30000"), playback.sent)
    }

    @Test
    fun `a finished slot does not resume on attach`() {
        val (renderer, _) = rendererWith(slot(positionMillis = 60_000, durationMillis = 60_000))

        renderer.attach(playback)

        assertEquals(emptyList<String>(), playback.sent)
    }

    @Test
    fun `losing the browser while playing leaves the card paused`() {
        val (renderer, client) = rendererWith()
        renderer.attach(playback)
        playback.listener!!.onMediaChanged(playing())
        assertEquals(MediaStateDto.Playback.PLAYING, client.handle.state.playback)

        renderer.detach()

        assertEquals(MediaStateDto.Playback.PAUSED, client.handle.state.playback)
    }

    private fun mix() = BrowserMediaQueue(
        title = "Mix",
        shape = BrowserMediaQueue.Shape.LIST,
        cursor = 0,
        entries = listOf(BrowserMediaQueue.Entry("song", "band", "", VIDEO), BrowserMediaQueue.Entry("next", "band", "", NEXT))
    )

    @Test
    fun `the browser queue reaches the session`() {
        val (renderer, client) = rendererWith()
        renderer.attach(playback)

        playback.queueListener!!.onQueueChanged(mix())

        assertEquals(listOf(VIDEO, NEXT), client.handle.state.queue.entries.map { it.uri })
    }

    @Test
    fun `the queue the browser already has is sent on attach`() {
        val (renderer, client) = rendererWith()
        playback.queue = mix()

        renderer.attach(playback)

        assertEquals(2, client.handle.state.queue.entries.size)
    }

    @Test
    fun `losing the browser empties the queue`() {
        val (renderer, client) = rendererWith()
        renderer.attach(playback)
        playback.queueListener!!.onQueueChanged(mix())

        renderer.detach()

        assertEquals(emptyList<String>(), client.handle.state.queue.entries.map { it.uri })
    }

    private companion object {
        const val VIDEO = "https://www.youtube.com/watch?v=1"
        const val NEXT = "https://www.youtube.com/watch?v=2"
    }
}
