package proto.media.fiezta.app.features.domain.car.browser

import android.content.Context
import android.util.Log
import proto.media.fiezta.browser.FieztaBrowser

object CarBrowserHolder {

    interface Listener {
        fun onCreated(browser: FieztaBrowser)
        fun onReleased()
    }

    var listener: Listener? = null

    var current: FieztaBrowser? = null
        private set

    fun obtain(context: Context): FieztaBrowser =
        current ?: FieztaBrowser.createCar(context.applicationContext).also {
            current = it
            Log.d(TAG, "Car browser created")
            it.onEnvironmentEnded(::release)
            listener?.onCreated(it)
        }

    fun release() {
        val released = current ?: return
        Log.d(TAG, "Car browser released")
        listener?.onReleased()
        released.hyflex.destroy()
        current = null
    }

    private const val TAG = "CarBrowserHolder"
}
