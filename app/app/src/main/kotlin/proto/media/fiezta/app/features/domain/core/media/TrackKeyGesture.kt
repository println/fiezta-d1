package proto.media.fiezta.app.features.domain.core.media

class TrackKeyGesture(private val output: Output) {

    interface Output {
        fun skip(forward: Boolean)
        fun startSeek(forward: Boolean)
        fun stopSeek()
        fun tapThenHold(forward: Boolean)
        fun waitForSecondPress()
        fun cancelWait()
    }

    private enum class Mode { TAP, SEEK, GESTURE }

    private class Press(val forward: Boolean, val gestures: Boolean, val second: Boolean) {
        var mode = Mode.TAP
    }

    private var press: Press? = null
    private var pendingTap: Boolean? = null

    fun onDown(forward: Boolean, held: Boolean, gestures: Boolean) {
        if (held) onHeld() else onPressed(forward, gestures)
    }

    fun onUp() {
        val released = press ?: return
        press = null
        when (released.mode) {
            Mode.SEEK -> output.stopSeek()
            Mode.GESTURE -> Unit
            Mode.TAP -> onTapped(released)
        }
    }

    fun onWaitExpired() {
        val forward = pendingTap ?: return
        pendingTap = null
        output.skip(forward)
    }

    private fun onPressed(forward: Boolean, gestures: Boolean) {
        val pending = pendingTap
        if (pending != null) {
            output.cancelWait()
            if (pending != forward || !gestures) {
                pendingTap = null
                output.skip(pending)
            }
        }
        press = Press(forward, gestures, second = pendingTap == forward)
    }

    private fun onHeld() {
        val held = press ?: return
        if (held.mode != Mode.TAP) return
        if (held.second) {
            held.mode = Mode.GESTURE
            pendingTap = null
            output.tapThenHold(held.forward)
        } else {
            held.mode = Mode.SEEK
            output.startSeek(held.forward)
        }
    }

    private fun onTapped(tap: Press) {
        if (!tap.gestures) {
            output.skip(tap.forward)
            return
        }
        pendingTap?.let(output::skip)
        pendingTap = tap.forward
        output.waitForSecondPress()
    }
}
