package proto.media.fiezta.app.features.domain.core.media

sealed class OverlayKey {
    data class Tap(val forward: Boolean) : OverlayKey()
    data class Hold(val forward: Boolean) : OverlayKey()
    object PlayPause : OverlayKey()
}

class OverlayKeys {

    private var pressedForward: Boolean? = null
    private var held = false

    fun onDown(forward: Boolean, isHeld: Boolean): OverlayKey? {
        if (!isHeld) {
            pressedForward = forward
            held = false
            return null
        }
        if (held || pressedForward != forward) return null
        held = true
        return OverlayKey.Hold(forward)
    }

    fun onUp(): OverlayKey? {
        val forward = pressedForward ?: return null
        pressedForward = null
        return if (held) null else OverlayKey.Tap(forward)
    }
}
