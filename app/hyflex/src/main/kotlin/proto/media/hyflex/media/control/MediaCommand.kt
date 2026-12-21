package proto.media.hyflex.media.control

import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageDisplay
import timber.log.Timber

enum class ApplyResult {
    APPLIED, PARTIAL, PENDING;

    companion object {
        fun from(handledBy: String?): ApplyResult = when (handledBy?.trim('"')) {
            "applied", "session", "element" -> APPLIED
            "partial" -> PARTIAL
            else -> PENDING
        }
    }
}

enum class CommandOutcome { CONFIRMED, EXPIRED, CANCELLED }

fun interface MediaApplier {
    fun apply(command: MediaCommand, script: String, onResult: (ApplyResult) -> Unit)
}

fun interface Scheduler {
    fun after(delayMillis: Long, action: () -> Unit)
}

class RetryPolicy(val intervalMillis: Long, val limitMillis: Long)

class CommandRuntime(
    val applier: MediaApplier,
    val scheduler: Scheduler,
    val clock: () -> Long,
    val retry: RetryPolicy
)

abstract class MediaCommand(val commandId: String, val name: String) {

    protected open val waitsForMedia = false
    protected open val resendsAfterApplied = true
    open val needsUserActivation = false

    protected abstract fun script(start: MediaState?): String

    protected abstract fun isConfirmedBy(reading: MediaState, start: MediaState?): Boolean

    protected open fun isConfirmedByDisplay(display: PageDisplay): Boolean = false

    open fun holdsPosition(positionSeconds: Double): Boolean = false

    protected open val confirmsWhenAlreadyDone: Boolean = false

    private lateinit var runtime: CommandRuntime
    private lateinit var onEnd: (MediaCommand, CommandOutcome) -> Unit
    private var start: MediaState? = null
    private var startedAt = 0L
    private var sent = false
    private var attempts = 0
    private var lastResult: ApplyResult? = null
    private var finished = false

    fun start(runtime: CommandRuntime, lastReading: MediaState?, onEnd: (MediaCommand, CommandOutcome) -> Unit) {
        this.runtime = runtime
        this.onEnd = onEnd
        start = lastReading
        startedAt = runtime.clock()
        Timber.tag(TAG).d("[$commandId] $name started, waitsForMedia=$waitsForMedia, hasMedia=${hasMedia(lastReading)}")
        scheduleCheck()
        if (!waitsForMedia || hasMedia(lastReading)) send()
        if (sent && confirmsWhenAlreadyDone && lastReading != null && isConfirmedBy(lastReading, start)) {
            finish(CommandOutcome.CONFIRMED, "already ${lastReading.playback} at ${lastReading.positionSeconds}s")
        }
    }

    fun onReading(reading: MediaState) {
        if (finished) return
        if (!sent) {
            if (hasMedia(reading)) send()
            return
        }
        if (isConfirmedBy(reading, start)) {
            finish(CommandOutcome.CONFIRMED, "${reading.playback} at ${reading.positionSeconds}s")
        }
    }

    fun onDisplay(display: PageDisplay) {
        if (!finished && sent && isConfirmedByDisplay(display)) finish(CommandOutcome.CONFIRMED, "display $display")
    }

    fun onMediaReady() {
        if (!finished && !sent) send()
    }

    fun cancel(reason: String) {
        if (!finished) finish(CommandOutcome.CANCELLED, reason)
    }

    private fun send() {
        sent = true
        val attempt = ++attempts
        Timber.tag(TAG).d("[$commandId] $name attempt $attempt sent")
        runtime.applier.apply(this, script(start)) { result ->
            lastResult = result
            Timber.tag(TAG).d("[$commandId] $name attempt $attempt received: $result")
        }
    }

    private fun scheduleCheck() = runtime.scheduler.after(runtime.retry.intervalMillis) { check() }

    private fun check() {
        if (finished) return
        if (runtime.clock() - startedAt >= runtime.retry.limitMillis) {
            finish(CommandOutcome.EXPIRED, "after $attempts attempts, last=$lastResult")
            return
        }
        if (sent && (resendsAfterApplied || lastResult == ApplyResult.PENDING)) send()
        scheduleCheck()
    }

    private fun finish(outcome: CommandOutcome, detail: String) {
        finished = true
        Timber.tag(TAG).d("[$commandId] $name $outcome: $detail, attempts=$attempts, took ${runtime.clock() - startedAt}ms")
        onEnd(this, outcome)
    }

    private fun hasMedia(reading: MediaState?) = reading != null && reading.presence != MediaPresence.NONE

    private companion object {
        const val TAG = "HyflexCommands"
    }
}

class Play(commandId: String) : MediaCommand(commandId, "play") {
    override val confirmsWhenAlreadyDone = true
    override fun script(start: MediaState?) = MediaSessionCommands.play()
    override fun isConfirmedBy(reading: MediaState, start: MediaState?) = reading.playback == MediaPlayback.PLAYING
}

class Pause(commandId: String) : MediaCommand(commandId, "pause") {
    override val confirmsWhenAlreadyDone = true
    override fun script(start: MediaState?) = MediaSessionCommands.pause()
    override fun isConfirmedBy(reading: MediaState, start: MediaState?) =
        reading.playback == MediaPlayback.PAUSED || reading.playback == MediaPlayback.ENDED
}

class Stop(commandId: String) : MediaCommand(commandId, "stop") {
    override fun script(start: MediaState?) = MediaSessionCommands.stop()
    override fun isConfirmedBy(reading: MediaState, start: MediaState?) =
        reading.playback != MediaPlayback.PLAYING && reading.positionSeconds < 1.0
}

class SeekTo private constructor(
    commandId: String,
    name: String,
    override val waitsForMedia: Boolean,
    private val targetFrom: (MediaState?) -> Double
) : MediaCommand(commandId, name) {

    private var target: Double? = null

    override fun script(start: MediaState?) = MediaSessionCommands.seekTo(targetFor(start))

    override fun isConfirmedBy(reading: MediaState, start: MediaState?): Boolean {
        val wanted = targetFor(start)
        return reading.positionSeconds >= wanted && reading.positionSeconds < wanted + CONFIRM_WINDOW_SECONDS
    }

    override fun holdsPosition(positionSeconds: Double) = target?.let { positionSeconds < it } ?: false

    private fun targetFor(start: MediaState?) = target ?: targetFrom(start).coerceAtLeast(0.0).also { target = it }

    companion object {
        private const val CONFIRM_WINDOW_SECONDS = 30.0

        fun to(commandId: String, seconds: Int, waitsForMedia: Boolean = false) =
            SeekTo(commandId, "seekTo $seconds", waitsForMedia) { seconds.toDouble() }

        fun by(commandId: String, offsetSeconds: Int) =
            SeekTo(commandId, "seekBy $offsetSeconds", false) { (it?.positionSeconds ?: 0.0) + offsetSeconds }
    }
}

class SkipTrack private constructor(commandId: String, name: String, private val script: String) : MediaCommand(commandId, name) {

    override val resendsAfterApplied = false

    override fun script(start: MediaState?) = script

    override fun isConfirmedBy(reading: MediaState, start: MediaState?) =
        if (start == null) reading.presence != MediaPresence.NONE
        else reading.documentId != start.documentId || reading.metadata != start.metadata

    companion object {
        fun next(commandId: String) = SkipTrack(commandId, "nextTrack", MediaSessionCommands.nextTrack())
        fun previous(commandId: String) = SkipTrack(commandId, "previousTrack", MediaSessionCommands.previousTrack())
    }
}

class Fullscreen private constructor(
    commandId: String,
    name: String,
    private val wanted: PageDisplay
) : MediaCommand(commandId, name) {

    override val needsUserActivation = wanted == PageDisplay.FULLSCREEN

    override fun script(start: MediaState?) = "window.__hyflexPage ? window.__hyflexPage.$name() : null"

    override fun isConfirmedBy(reading: MediaState, start: MediaState?) = false

    override fun isConfirmedByDisplay(display: PageDisplay) = display == wanted

    companion object {
        fun enter(commandId: String) = Fullscreen(commandId, "enterFullscreen", PageDisplay.FULLSCREEN)
        fun exit(commandId: String) = Fullscreen(commandId, "exitFullscreen", PageDisplay.NORMAL)
    }
}
