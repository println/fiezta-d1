package proto.media.hyflex.api

sealed class GuardAction {
    data object None : GuardAction()
    data object Play : GuardAction()
    data class PlayFrom(val seconds: Double) : GuardAction()
}
