package proto.media.hyflex.api

sealed class ScreenTransitionAction {
    data object None : ScreenTransitionAction()
    data object Play : ScreenTransitionAction()
    data class PlayFrom(val seconds: Double) : ScreenTransitionAction()
}
