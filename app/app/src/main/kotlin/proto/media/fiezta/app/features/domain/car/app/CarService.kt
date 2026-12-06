package proto.media.fiezta.app.features.domain.car.app

import com.google.android.apps.auto.sdk.CarActivity
import com.google.android.apps.auto.sdk.CarActivityService

class CarService : CarActivityService() {

    override fun getCarActivity(): Class<out CarActivity> = MainCarActivity::class.java
}
