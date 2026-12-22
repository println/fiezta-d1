package proto.media.fiezta.browser.sample

import android.os.Bundle
import android.view.View
import android.view.Window
import android.widget.FrameLayout
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.browser.car.projection.CarActivityHost

class SampleCarActivity : CarActivity(), CarActivityHost {

    override val carWindow: Window
        get() = super.c()

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        setContentView(FrameLayout(this).apply { id = CONTAINER_ID })
        carUiController.statusBarController.hideAppHeader()
        carUiController.statusBarController.hideConnectivityLevel()
        if (supportFragmentManager.findFragmentById(CONTAINER_ID) == null) {
            supportFragmentManager.beginTransaction().add(CONTAINER_ID, SampleCarBrowserFragment()).commitNow()
        }
    }

    private companion object {
        val CONTAINER_ID = View.generateViewId()
    }
}
