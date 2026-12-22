package proto.media.fiezta.browser.car.events

enum class CarEvent {
    LEFT,
    RIGHT,
    COMMIT,
    SHORTCUT1,
    SHORTCUT2,
    MEDIA_NEXT,
    MEDIA_PREVIOUS,
    MEDIA_SEEK_FORWARD,
    MEDIA_SEEK_BACKWARD,
    MEDIA_PLAY_PAUSE,
    MEDIA_TOGGLE_FULLSCREEN,
    MEDIA_ENTER_FULLSCREEN,
    MEDIA_ENTER_FULLSCREEN_NATIVE,
    MEDIA_EXIT_FULLSCREEN;

    companion object {
        fun move(forward: Boolean) = if (forward) RIGHT else LEFT
        fun shortcut(forward: Boolean) = if (forward) SHORTCUT1 else SHORTCUT2
    }
}
