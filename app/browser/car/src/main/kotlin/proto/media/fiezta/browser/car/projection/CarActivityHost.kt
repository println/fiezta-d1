package proto.media.fiezta.browser.car.projection

import android.view.Window

interface CarActivityHost {
    val carWindow: Window
    fun addActivityCallback(listener: Callbacks)
    fun removeActivityCallback(listener: Callbacks)

    interface Callbacks {
        fun onConfigChanged()
        fun onWindowFocusChanged(hasFocus: Boolean)
    }
}
