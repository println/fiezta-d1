package proto.media.fiezta.browser.car.toolbar

object CarToolbarAutoHide {

    fun canHide(autoHideEnabled: Boolean, isOverlayOpen: Boolean, isFullScreen: Boolean): Boolean =
        autoHideEnabled && !isOverlayOpen && !isFullScreen
}
