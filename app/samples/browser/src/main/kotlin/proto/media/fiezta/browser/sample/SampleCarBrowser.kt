package proto.media.fiezta.browser.sample

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser

object SampleCarBrowser {

    private var current: FieztaBrowser? = null

    fun obtain(context: Context): FieztaBrowser =
        current ?: FieztaBrowser.createCar(context.applicationContext).also { current = it }

    fun release() {
        current?.hyflex?.destroy()
        current = null
    }
}
