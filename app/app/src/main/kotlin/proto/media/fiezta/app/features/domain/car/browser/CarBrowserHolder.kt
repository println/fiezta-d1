package proto.media.fiezta.app.features.domain.car.browser

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser
import timber.log.Timber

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
            Timber.tag(TAG).d("Car browser created")
            it.onEnvironmentEnded(::release)
            listener?.onCreated(it)
        }

    fun release() {
        val released = current ?: return
        Timber.tag(TAG).d("Car browser released")
        listener?.onReleased()
        released.hyflex.destroy()
        current = null
    }

    private const val TAG = "CarBrowserHolder"
}
