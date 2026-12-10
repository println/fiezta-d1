package proto.media.fiezta.browser.media

import proto.media.fiezta.browser.CommandIds
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.api.PlaybackVerdict
import proto.media.hyflex.pagescripts.DocumentStage
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.abs
import timber.log.Timber

class BrowserMedia internal constructor(private val hyflex: HyflexBrowser) {

    private val listeners = CopyOnWriteArraySet<BrowserMediaListener>()
    private val queueListeners = CopyOnWriteArraySet<BrowserQueueListener>()
    private var heldQueue: BrowserMediaQueue? = null
    private var awaitingFirstState = false
    private var resumeTargetSeconds: Int? = null
    private var resumeCommandId: String? = null
    private var lastLoggedSummary: String? = null
    private var lastLoggedPositionSeconds = 0.0
    private val documentUrls = DocumentUrls()

    var state: BrowserMediaState? = null
        private set

    var queue: BrowserMediaQueue = BrowserMediaQueue.EMPTY
        private set

    val isPlaying: Boolean
        get() = hyflex.media.playback.verdict == PlaybackVerdict.PLAYING

    init {
        hyflex.media.addListener(object : MediaListener {
            override fun onMediaStateChanged(media: MediaState) = onHyflexState(media)
        })
        hyflex.page.addListener(object : PageListener {
            override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) {
                documentUrls.record(documentId, url)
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

    fun play(commandId: String = CommandIds.next()) = hyflex.media.play(commandId)

    fun pause(commandId: String = CommandIds.next()) = hyflex.media.pause(commandId)

    fun stop(commandId: String = CommandIds.next()) = hyflex.media.stop(commandId)

    fun next(commandId: String = CommandIds.next()) = hyflex.media.nextTrack(commandId)

    fun previous(commandId: String = CommandIds.next()) = hyflex.media.previousTrack(commandId)

    fun seekTo(positionMillis: Long, commandId: String = CommandIds.next()) =
        hyflex.media.seekTo((positionMillis / MILLIS_PER_SECOND).toInt(), commandId)

    fun seekBy(seconds: Int, commandId: String = CommandIds.next()) = hyflex.media.seekBy(seconds, commandId)

    fun open(url: String, positionMillis: Long, commandId: String = CommandIds.next()) {
        Timber.tag(TAG).d("[$commandId] open $url at ${positionMillis}ms")
        val startAtSeconds = (positionMillis / MILLIS_PER_SECOND).toInt().takeIf { it > 0 }
        resumeTargetSeconds = startAtSeconds
        resumeCommandId = commandId
        awaitingFirstState = startAtSeconds != null
        hyflex.navigation.load(url, commandId = commandId, startAtSeconds = startAtSeconds)
    }

    private fun onHyflexState(media: MediaState) {
        awaitingFirstState = false
        heldQueue?.let {
            heldQueue = null
            updateQueue(it)
        }
        logIfChanged(media)
        if (media.playback == MediaPlayback.PLAYING) resumeTargetSeconds?.let { checkResumed(it, media.positionSeconds) }
        val current = MediaStateMapping.toBrowserState(media, documentUrls.of(media.documentId) ?: hyflex.navigation.url)?.copy(commandId = media.commandId)
        val report = MediaStateMapping.toReport(state, current)
        state = current
        report?.let { reported ->
            listeners.forEach { it.onMediaChanged(reported) }
        }
    }

    private fun updateQueue(read: BrowserMediaQueue) {
        if (awaitingFirstState) {
            Timber.tag(TAG).d("Queue ${read.shape} held until the first media state of the resume")
            heldQueue = read
            return
        }
        if (read == queue) return
        queue = read
        Timber.tag(TAG).d("Queue ${read.shape} with ${read.entries.size} entries, cursor ${read.cursor}")
        queueListeners.forEach { it.onQueueChanged(read) }
    }

    private fun logIfChanged(media: MediaState) {
        val summary = "${media.presence} ${media.playback} \"${media.metadata.title}\""
        val position = media.positionSeconds
        if (summary == lastLoggedSummary && abs(position - lastLoggedPositionSeconds) < LOG_POSITION_STEP_SECONDS) return
        lastLoggedSummary = summary
        lastLoggedPositionSeconds = position
        Timber.tag(TAG).d("[${media.commandId}] media: $summary at ${position.toInt()}s of ${media.durationSeconds?.toInt()}s")
    }

    private fun checkResumed(targetSeconds: Int, positionSeconds: Double) {
        resumeTargetSeconds = null
        val line = "[$resumeCommandId] resumed: requested=${targetSeconds}s, actual=${positionSeconds.toInt()}s"
        if (abs(positionSeconds - targetSeconds) > RESUME_TOLERANCE_SECONDS) Timber.tag(TAG).w(line) else Timber.tag(TAG).d(line)
    }

    private companion object {
        const val TAG = "BrowserMedia"
        const val MILLIS_PER_SECOND = 1_000L
        const val RESUME_TOLERANCE_SECONDS = 5
        const val LOG_POSITION_STEP_SECONDS = 30
    }
}
