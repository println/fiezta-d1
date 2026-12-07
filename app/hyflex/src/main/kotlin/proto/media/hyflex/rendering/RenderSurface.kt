package proto.media.hyflex.rendering

import android.content.Context
import android.view.View
import android.webkit.WebView
import timber.log.Timber
import proto.media.hyflex.api.BrowserListener
import proto.media.hyflex.api.HyflexGearhead

internal class RenderSurface(
    private val appContext: Context,
    private val gearhead: HyflexGearhead?,
    private val listeners: List<BrowserListener>
) {

    var mode: RenderMode = RenderMode.BACKGROUND
        private set

    private var lastAttachedWidth = 0
    private var lastAttachedHeight = 0

    fun apply(view: WebView?, mode: RenderMode, force: Boolean = false) {
        if (mode == this.mode && !force) return
        Timber.tag("HyflexView").d("render mode ${this.mode} -> $mode hasView=${view != null}")
        this.mode = mode
        if (view != null) {
            if (mode == RenderMode.BACKGROUND) layoutOffscreen(view)
            gearhead?.onRenderModeChanged(view, mode)
        }
        listeners.forEach { it.onRenderModeChanged(mode) }
    }

    fun rememberAttachedSize(view: View) {
        if (view.width > 0 && view.height > 0) {
            lastAttachedWidth = view.width
            lastAttachedHeight = view.height
        }
    }

    private fun layoutOffscreen(view: WebView) {
        if (view.parent != null) return
        val display = appContext.resources.displayMetrics
        val width = if (lastAttachedWidth > 0) lastAttachedWidth else display.widthPixels
        val height = if (lastAttachedHeight > 0) lastAttachedHeight else display.heightPixels
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
    }
}
