package proto.media.fiezta.browser.sample

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.car.page.CarPageExtensions

object SampleCarBrowser {

    private var current: FieztaBrowser? = null

    fun obtain(context: Context): FieztaBrowser =
        current ?: FieztaBrowser.createCar(context.applicationContext).also {
            it.install(CarPageExtensions.create(context.applicationContext, it))
            current = it
        }

    fun release() {
        current?.destroy()
        current = null
    }
}
