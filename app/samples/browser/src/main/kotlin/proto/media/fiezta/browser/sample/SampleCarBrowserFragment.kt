package proto.media.fiezta.browser.sample

import android.content.Context
import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.car.CarBrowserFragment

class SampleCarBrowserFragment : CarBrowserFragment() {

    override val fieztaBrowser: FieztaBrowser
        get() = SampleCarBrowser.obtain(context!!)

    override val appInfo: String = "Browser Sample"

    override fun onUnhandledKeyEvent(event: KeyEvent) = Unit

    override fun onDpad(keyCode: Int): Boolean = fieztaBrowser.dispatchDpad(keyCode)

    private val keyReceiver = SampleKeyReceiver { fieztaBrowser }

    override fun onAttach(context: Context?) {
        super.onAttach(context)
        keyReceiver.register(context!!)
    }

    override fun onDetach() {
        context?.let(keyReceiver::unregister)
        super.onDetach()
    }
}
