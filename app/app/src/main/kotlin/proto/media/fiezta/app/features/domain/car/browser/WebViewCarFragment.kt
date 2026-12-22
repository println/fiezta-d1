package proto.media.fiezta.app.features.domain.car.browser

import android.view.KeyEvent
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.R
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.FieztaBrowsers
import proto.media.fiezta.browser.car.CarBrowserFragment

class WebViewCarFragment : CarBrowserFragment() {

    override val fieztaBrowser: FieztaBrowser
        get() = FieztaBrowsers.car.obtain(context!!)

    override val appInfo: String
        get() = "${getString(R.string.app_name)} v${BuildConfig.VERSION_NAME}"

    override fun onUnhandledKeyEvent(event: KeyEvent) = Unit

    override fun onDpad(keyCode: Int): Boolean = fieztaBrowser.dispatchDpad(keyCode)
}
