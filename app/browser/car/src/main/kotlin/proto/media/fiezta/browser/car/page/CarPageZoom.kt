package proto.media.fiezta.browser.car.page

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.BrowserStateListener
import proto.media.fiezta.browser.api.ObservableValue
import proto.media.fiezta.browser.api.PageZoom
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import timber.log.Timber

class CarPageZoom(context: Context, private val browser: FieztaBrowser) : PageZoom {

    override val percent = ObservableValue(CarBrowserSettings.getZoomPercent(context))

    init {
        applyInitialScale()
        browser.addListener(object : BrowserStateListener {
            override fun onViewRecreated() = applyInitialScale()
        })
    }

    override fun set(percent: Int) {
        val applied = this.percent.value
        if (percent == applied) return
        Timber.tag(TAG).d("zoom $applied% -> $percent%")
        browser.hyflex.page.setInitialScale(percent)
        browser.hyflex.page.zoomBy(percent.toFloat() / applied)
        this.percent.value = percent
    }

    private fun applyInitialScale() = browser.hyflex.page.setInitialScale(percent.value)

    private companion object {
        const val TAG = "CarPageZoom"
    }
}
