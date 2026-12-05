package proto.media.fiezta.app.features.domain.car.app

import com.google.android.apps.auto.sdk.CarActivity
import com.google.android.apps.auto.sdk.CarActivityService
import proto.media.fiezta.app.features.domain.car.browser.CarBrowserHolder

class CarService : CarActivityService() {

    override fun getCarActivity(): Class<out CarActivity> = MainCarActivity::class.java

    override fun onDestroy() {
        CarBrowserHolder.release()
        super.onDestroy()
    }
}
