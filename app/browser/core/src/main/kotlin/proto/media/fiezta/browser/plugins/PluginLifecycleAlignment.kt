package proto.media.fiezta.browser.plugins

import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PageVisibility
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.rendering.RenderMode

fun DocumentStage.toPageStage(): PageStage = when (this) {
    DocumentStage.COMMITTED -> PageStage.COMMITTED
    DocumentStage.DOM_READY -> PageStage.DOM_READY
    DocumentStage.LOADED -> PageStage.LOADED
    DocumentStage.IDLE -> PageStage.IDLE
    DocumentStage.ROUTE_CHANGED -> PageStage.ROUTE_CHANGED
}

fun RenderMode.toPageVisibility(): PageVisibility = when (this) {
    RenderMode.FOREGROUND -> PageVisibility.FOREGROUND
    RenderMode.BACKGROUND -> PageVisibility.BACKGROUND
}
