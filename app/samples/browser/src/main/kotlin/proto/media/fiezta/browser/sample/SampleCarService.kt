package proto.media.fiezta.browser.sample

import com.google.android.apps.auto.sdk.CarActivity
import com.google.android.apps.auto.sdk.CarActivityService

class SampleCarService : CarActivityService() {
    override fun getCarActivity(): Class<out CarActivity> = SampleCarActivity::class.java

    override fun onDestroy() {
        SampleCarBrowser.release()
        super.onDestroy()
    }
}
