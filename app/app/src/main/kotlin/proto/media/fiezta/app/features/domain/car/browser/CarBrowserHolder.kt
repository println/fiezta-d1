package proto.media.fiezta.app.features.domain.car.browser

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser

object CarBrowserHolder {

    var current: FieztaBrowser? = null
        private set

    fun obtain(context: Context): FieztaBrowser =
        current ?: FieztaBrowser.createCar(context.applicationContext).also { current = it }

    fun release() {
        current?.hyflex?.destroy()
        current = null
    }
}
