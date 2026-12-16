package proto.media.fiezta.player

class SkipKeyGesture {

    enum class Command { SKIP_TO_NEXT, SKIP_TO_PREVIOUS, FAST_FORWARD, REWIND }

    private var pressed = false
    private var held = false
    private var forward = true

    fun onDown(forward: Boolean, repeated: Boolean): Command? {
        if (!repeated) {
            pressed = true
            held = false
            this.forward = forward
            return null
        }
        if (!pressed || held) return null
        held = true
        return seek()
    }

    fun onStillHeld(): Command? = if (pressed && held) seek() else null

    private fun seek() = if (forward) Command.FAST_FORWARD else Command.REWIND

    fun onUp(forward: Boolean): Command? {
        if (!pressed) return null
        pressed = false
        if (held) return null
        return if (forward) Command.SKIP_TO_NEXT else Command.SKIP_TO_PREVIOUS
    }
}
