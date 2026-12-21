package proto.media.fiezta.browser

import android.content.Context
import android.view.ViewGroup
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.view.HyflexView

class FieztaBrowserView internal constructor(context: Context, private val engine: HyflexBrowser) : HyflexView(context) {

    fun showIn(slot: ViewGroup) {
        (parent as? ViewGroup)?.removeView(this)
        slot.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        attach(engine, slot.context)
    }

    fun removeFromScreen() {
        detach()
        (parent as? ViewGroup)?.removeView(this)
    }
}
