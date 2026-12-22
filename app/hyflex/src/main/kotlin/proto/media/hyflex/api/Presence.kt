package proto.media.hyflex.api

enum class Presence {
    BACKGROUND, ON_SCREEN, FOREGROUND;

    companion object {
        fun of(attached: Boolean, focused: Boolean): Presence = when {
            !attached -> BACKGROUND
            focused -> FOREGROUND
            else -> ON_SCREEN
        }
    }
}
