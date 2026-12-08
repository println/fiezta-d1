package proto.media.fiezta.browser.media

import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.pagescripts.DocumentStage
import java.util.concurrent.CopyOnWriteArraySet
import timber.log.Timber

class BrowserMedia internal constructor(private val hyflex: HyflexBrowser) {

    private val listeners = CopyOnWriteArraySet<BrowserMediaListener>()
    private val queueListeners = CopyOnWriteArraySet<BrowserQueueListener>()
    private var pendingSeekSeconds: Int? = null

    var state: BrowserMediaState? = null
        private set

    var queue: BrowserMediaQueue = BrowserMediaQueue.EMPTY
        private set

    init {
        hyflex.media.addListener(object : MediaListener {
            override fun onMediaStateChanged(media: MediaState) = onHyflexState(media)
        })
        hyflex.page.addListener(object : PageListener {
            override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) {
                if (stage == DocumentStage.COMMITTED) updateQueue(BrowserMediaQueue.EMPTY)
            }
        })
        hyflex.scripts.addBridge(MediaQueueBridge.NAME, MediaQueueBridge { updateQueue(MediaQueueJson.parse(it)) })
    }

    fun addListener(listener: BrowserMediaListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: BrowserMediaListener) {
        listeners.remove(listener)
    }

    fun addQueueListener(listener: BrowserQueueListener) {
        queueListeners.add(listener)
    }

    fun removeQueueListener(listener: BrowserQueueListener) {
        queueListeners.remove(listener)
    }

    fun play() = hyflex.media.play()

    fun pause() = hyflex.media.pause()

    fun stop() = hyflex.media.stop()

    fun next() = hyflex.media.nextTrack()

    fun previous() = hyflex.media.previousTrack()

    fun seekTo(positionMillis: Long) = hyflex.media.seekTo((positionMillis / MILLIS_PER_SECOND).toInt())

    fun seekBy(seconds: Int) = hyflex.media.seekBy(seconds)

    fun open(url: String, positionMillis: Long) {
        Timber.tag(TAG).d("Open $url at ${positionMillis}ms")
        pendingSeekSeconds = (positionMillis / MILLIS_PER_SECOND).toInt().takeIf { it > 0 }
        hyflex.navigation.load(url)
    }

    private fun onHyflexState(media: MediaState) {
        Timber.tag(TAG).d("In $media, pending seek ${pendingSeekSeconds}s")
        if (media.presence != MediaPresence.NONE) pendingSeekSeconds?.let(::seekOnce)
        val current = MediaStateMapping.toBrowserState(media, hyflex.navigation.url)
        val report = MediaStateMapping.toReport(state, current)
        state = current
        report?.let { reported ->
            Timber.tag(TAG).d("Out $reported")
            listeners.forEach { it.onMediaChanged(reported) }
        }
    }

    private fun updateQueue(read: BrowserMediaQueue) {
        if (read == queue) return
        queue = read
        Timber.tag(TAG).d("Queue ${read.shape} with ${read.entries.size} entries, cursor ${read.cursor}")
        queueListeners.forEach { it.onQueueChanged(read) }
    }

    private fun seekOnce(seconds: Int) {
        pendingSeekSeconds = null
        Timber.tag(TAG).d("Resuming at ${seconds}s")
        hyflex.media.seekTo(seconds)
    }

    private companion object {
        const val TAG = "BrowserMedia"
        const val MILLIS_PER_SECOND = 1_000L
    }
}
