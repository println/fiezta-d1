package proto.media.fiezta.browser.car.fullscreen

enum class AutoFullscreenState { OFF, WAITING, REQUESTED, ENTERED, GAVE_UP }

class AutoFullscreen(
    private val isEnabled: () -> Boolean,
    private val currentUrl: () -> String?,
    private val request: () -> Unit,
    private val scheduleAfter: (Long, () -> Unit) -> Unit,
    private val log: (String) -> Unit,
    private val onChanged: (AutoFullscreenState) -> Unit
) {

    var state = AutoFullscreenState.OFF
        private set

    private val playbackAdvance = PlaybackAdvanceWatch()
    private var failures = AutoFullscreenFailures()
    private var foreground = false
    private var advancing = false
    private var fullscreen = false
    private var userActed = false
    private var requestNumber = 0

    fun onPresence(foreground: Boolean) {
        this.foreground = foreground
        if (!foreground) userActed = false
        evaluate("foreground=$foreground")
    }

    fun onMedia(track: String, playing: Boolean, positionMillis: Long) {
        advancing = playbackAdvance.advanced(track, playing, positionMillis)
        evaluate("advancing=$advancing")
    }

    fun onDisplay(fullscreen: Boolean) {
        this.fullscreen = fullscreen
        val byUser = userActed
        userActed = false
        if (fullscreen) {
            failures = AutoFullscreenFailures()
            playbackAdvance.clearDecline()
        } else if (byUser) {
            playbackAdvance.declineCurrentTrack()
        }
        if (!fullscreen) advancing = false
        evaluate("fullscreen=$fullscreen, byUser=$byUser")
    }

    fun onUserAction() {
        userActed = true
    }

    fun onFocusLost() {
        userActed = false
    }

    fun onUnavailable() {
        if (state == AutoFullscreenState.REQUESTED) fail("page refused it")
    }

    fun onPageLoading() {
        playbackAdvance.clearDecline()
        failures = AutoFullscreenFailures()
        advancing = false
        requestNumber++
        if (state == AutoFullscreenState.REQUESTED) move(AutoFullscreenState.WAITING, "new page")
        evaluate("new page")
    }

    fun onSettingChanged() = evaluate("setting changed")

    private fun evaluate(cause: String) {
        val next = when {
            fullscreen -> AutoFullscreenState.ENTERED
            !isEnabled() -> AutoFullscreenState.OFF
            failures.gaveUpOn(currentUrl()) -> AutoFullscreenState.GAVE_UP
            state == AutoFullscreenState.REQUESTED -> AutoFullscreenState.REQUESTED
            else -> AutoFullscreenState.WAITING
        }
        move(next, cause)
        if (state == AutoFullscreenState.WAITING && foreground && advancing) send()
    }

    private fun send() {
        val number = ++requestNumber
        move(AutoFullscreenState.REQUESTED, "foreground and media advancing")
        request()
        scheduleAfter(CONFIRM_MILLIS) {
            if (number == requestNumber && state == AutoFullscreenState.REQUESTED) fail("not fullscreen after ${CONFIRM_MILLIS}ms")
        }
    }

    private fun fail(reason: String) {
        failures = failures.failedAt(currentUrl())
        advancing = false
        move(AutoFullscreenState.WAITING, "failed: $reason")
        evaluate("after failure")
    }

    private fun move(next: AutoFullscreenState, cause: String) {
        if (next == state) return
        log("auto fullscreen $state -> $next: $cause")
        state = next
        onChanged(next)
    }

    private companion object {
        const val CONFIRM_MILLIS = 5_000L
    }
}
