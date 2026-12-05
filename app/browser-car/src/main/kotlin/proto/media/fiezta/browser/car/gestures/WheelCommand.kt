package proto.media.fiezta.browser.car.gestures

enum class WheelCommand {
    LEFT,
    RIGHT,
    COMMIT,
    SHORTCUT1,
    SHORTCUT2;

    companion object {
        fun move(forward: Boolean) = if (forward) RIGHT else LEFT
        fun shortcut(forward: Boolean) = if (forward) SHORTCUT1 else SHORTCUT2
    }
}
