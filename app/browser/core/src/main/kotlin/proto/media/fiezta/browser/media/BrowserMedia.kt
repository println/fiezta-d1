package proto.media.fiezta.browser.media

import android.os.Handler
import android.os.Looper
import proto.media.fiezta.browser.CommandIds
import proto.media.fiezta.browser.media.retry.PlayIntent
import proto.media.fiezta.browser.media.retry.PlayStep
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.BrowserListener
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.media.control.CommandOutcome
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.api.PlaybackVerdict
import proto.media.hyflex.pagescripts.DocumentStage
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.abs
import timber.log.Timber

class BrowserMedia internal constructor(
    private val hyflex: HyflexBrowser,
    private val skipOnPage: (forward: Boolean, commandId: String) -> Boolean
) {

    private val listeners = CopyOnWriteArraySet<BrowserMediaListener>()
    private val queueListeners = CopyOnWriteArraySet<BrowserQueueListener>()
    private var heldQueue: BrowserMediaQueue? = null
    private val filter = MediaStateFilter()
    private var awaitingFirstState = false
    private var resumeTargetSeconds: Int? = null
    private var resumeCommandId: String? = null
    private var lastLoggedSummary: String? = null
    private var lastLoggedPositionSeconds = 0.0
    private val documentUrls = DocumentUrls()
    private val playIntent = PlayIntent()
    private val handler = Handler(Looper.getMainLooper())
    private var pageSkip: PageSkip? = null
    private val stallCheck = Runnable(::onPlayIntentStalled)
    private var lastProgress: Pair<MediaPlayback, Double>? = null

    val state: BrowserMediaState?
        get() = filter.published

    var queue: BrowserMediaQueue = BrowserMediaQueue.EMPTY
        private set

    val isPlaying: Boolean
        get() = hyflex.media.playback.verdict == PlaybackVerdict.PLAYING

    init {
        hyflex.media.addListener(object : MediaListener {
            override fun onMediaStateChanged(media: MediaState) = onHyflexState(media)
            override fun onMediaCommandEnded(commandId: String, command: String, outcome: CommandOutcome) = playIntent.onAttemptEnded(commandId)
        })
        hyflex.page.addListener(object : PageListener {
            override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) {
                documentUrls.record(documentId, url)
                if (stage != DocumentStage.COMMITTED) return
                updateQueue(BrowserMediaQueue.EMPTY)
                playIntent.onDocumentCommitted(documentId)
            }
        })
        hyflex.addListener(object : BrowserListener {
            override fun onViewDestroyed() = dropPlayIntent("the WebView was destroyed")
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

    val reliable = Reliable()

    fun play(commandId: String = CommandIds.next()) = afterDroppingPlayIntent { hyflex.media.play(commandId) }

    fun pause(commandId: String = CommandIds.next()) = afterDroppingPlayIntent { filter.onPauseRequested(); hyflex.media.pause(commandId) }

    fun stop(commandId: String = CommandIds.next()) = afterDroppingPlayIntent { filter.onPauseRequested(); hyflex.media.stop(commandId) }

    fun next(commandId: String = CommandIds.next()) = afterDroppingPlayIntent { requestTrack(); hyflex.media.nextTrack(commandId) }

    fun previous(commandId: String = CommandIds.next()) = afterDroppingPlayIntent { requestTrack(); hyflex.media.previousTrack(commandId) }

    fun seekTo(positionMillis: Long, commandId: String = CommandIds.next()) =
        afterDroppingPlayIntent { hyflex.media.seekTo((positionMillis / MILLIS_PER_SECOND).toInt(), commandId) }

    fun seekBy(seconds: Int, commandId: String = CommandIds.next()) = afterDroppingPlayIntent { hyflex.media.seekBy(seconds, commandId) }

    fun open(url: String, positionMillis: Long, commandId: String = CommandIds.next()) = afterDroppingPlayIntent { requestTrack(url); load(url, positionMillis, commandId) }

    inner class Reliable internal constructor() {

        fun open(url: String, positionMillis: Long, commandId: String = CommandIds.next()) {
            requestTrack(url)
            dropPageSkip()
            playIntent.cancel()
            handler.removeCallbacks(stallCheck)
            val forward = when (url.takeIf { positionMillis == 0L }) {
                queue.entries.getOrNull(queue.cursor + 1)?.url -> true
                queue.entries.getOrNull(queue.cursor - 1)?.url -> false
                else -> null
            }
            if (forward != null && skipOnPage(forward, commandId)) {
                awaitPageSkip(url, commandId)
                return
            }
            openAndPlay(url, positionMillis, commandId)
        }
    }

    private class PageSkip(val commandId: String, val fromTitle: String?, val fallback: Runnable)

    private fun awaitPageSkip(url: String, commandId: String) {
        Timber.tag(TAG).d("[$commandId] skip sent to the page, $url opens if the track does not change")
        val fallback = Runnable {
            pageSkip = null
            Timber.tag(TAG).d("[$commandId] the page did not change the track, opening $url")
            openAndPlay(url, 0L, commandId)
        }
        pageSkip = PageSkip(commandId, hyflex.media.state?.metadata?.title, fallback)
        handler.postDelayed(fallback, PAGE_SKIP_WINDOW_MILLIS)
    }

    private fun confirmPageSkipIfTrackChanged(media: MediaState) {
        val pending = pageSkip ?: return
        if (media.presence == MediaPresence.NONE || media.metadata.title == pending.fromTitle) return
        handler.removeCallbacks(pending.fallback)
        pageSkip = null
        Timber.tag(TAG).d("[${pending.commandId}] the page changed the track: \"${media.metadata.title}\"")
    }

    private fun dropPageSkip() {
        pageSkip?.let { handler.removeCallbacks(it.fallback) }
        pageSkip = null
    }

    private fun openAndPlay(url: String, positionMillis: Long, commandId: String) {
        playIntent.start(commandId)
        Timber.tag(TAG).d("[$commandId] play intent started for $url")
        watchForStall()
        load(url, positionMillis, commandId)
    }

    private fun afterDroppingPlayIntent(command: () -> Unit) {
        dropPlayIntent("a newer command")
        command()
    }

    private fun dropPlayIntent(reason: String) {
        playIntent.commandId?.let { Timber.tag(TAG).d("[$it] play intent dropped by $reason") }
        playIntent.cancel()
        handler.removeCallbacks(stallCheck)
        dropPageSkip()
    }

    private fun load(url: String, positionMillis: Long, commandId: String) {
        Timber.tag(TAG).d("[$commandId] open $url at ${positionMillis}ms")
        lastProgress = null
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
        confirmPageSkipIfTrackChanged(media)
        playIntent.commandId?.let {
            applyPlayStep(playIntent.onMedia(media.documentId, media.presence, media.playback), it, media.playback)
            val progress = media.playback to media.positionSeconds
            if (progress != lastProgress) watchForStall()
            lastProgress = progress
        }
        if (media.playback == MediaPlayback.PLAYING) resumeTargetSeconds?.let { checkResumed(it, media.positionSeconds) }
        val previous = state
        val page = MediaStateMapping.toBrowserState(media, documentUrls.of(media.documentId) ?: hyflex.navigation.url)?.copy(commandId = media.commandId)
        filter.onPage(page)?.let { report(previous, it) }
    }

    internal fun onPluginTrack(json: String) {
        val track = PluginTrackJson.parse(json)
        Timber.tag(TAG).d("plugin track received: ${track?.title} at ${track?.url}, ad=${track?.ad}")
        val previous = state
        filter.onPluginTrack(track)?.let { report(previous, it) }
    }

    private fun requestTrack(url: String? = null) {
        val previous = state
        filter.onTrackRequested(url)?.let { report(previous, it) }
    }

    private fun report(previous: BrowserMediaState?, reported: BrowserMediaState) {
        if (reported.buffering != previous?.buffering) Timber.tag(TAG).d("buffering=${reported.buffering}, playing=${reported.playing} at ${reported.mediaUri}")
        listeners.forEach { it.onMediaChanged(reported) }
    }

    private fun watchForStall() {
        handler.removeCallbacks(stallCheck)
        if (playIntent.isActive) handler.postDelayed(stallCheck, PLAY_STALL_WINDOW_MILLIS)
    }

    private fun onPlayIntentStalled() {
        val commandId = playIntent.commandId ?: return
        val playback = hyflex.media.state?.playback
        Timber.tag(TAG).d("[$commandId] play intent: no media event for ${PLAY_STALL_WINDOW_MILLIS}ms, media $playback")
        applyPlayStep(playIntent.onStalled(), commandId, playback)
        watchForStall()
    }

    private fun applyPlayStep(step: PlayStep, commandId: String, playback: MediaPlayback?) {
        when (step) {
            PlayStep.WAIT -> return
            PlayStep.CONFIRMED -> Timber.tag(TAG).d("[$commandId] play intent confirmed: $playback")
            PlayStep.PLAY -> {
                Timber.tag(TAG).d("[$commandId] play intent: media $playback without our command, sending play")
                hyflex.media.play(commandId)
            }
            PlayStep.RELOAD -> {
                Timber.tag(TAG).d("[$commandId] play intent: play did not start the media, reloading the page")
                hyflex.navigation.reload()
            }
            PlayStep.GIVE_UP -> {
                Timber.tag(TAG).w("[$commandId] play intent given up: media still $playback, pausing so the player stops showing it as playing")
                hyflex.media.pause(commandId)
            }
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
        const val PAGE_SKIP_WINDOW_MILLIS = 4_000L
        const val PLAY_STALL_WINDOW_MILLIS = 20_000L
    }
}
