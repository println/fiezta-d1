package proto.media.fiezta.browser.sample

import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.Window
import android.widget.FrameLayout
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.browser.car.projection.CarActivityHost

class SampleCarActivity : CarActivity(), CarActivityHost {

    private val callbacks = mutableSetOf<CarActivityHost.Callbacks>()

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

    override fun onWindowFocusChanged(hasFocus: Boolean, b1: Boolean) {
        super.onWindowFocusChanged(hasFocus, b1)
        callbacks.forEach { it.onWindowFocusChanged(hasFocus) }
    }

    override fun onConfigurationChanged(configuration: Configuration) {
        super.onConfigurationChanged(configuration)
        callbacks.forEach { it.onConfigChanged() }
    }

    override fun addActivityCallback(listener: CarActivityHost.Callbacks) {
        callbacks.add(listener)
    }

    override fun removeActivityCallback(listener: CarActivityHost.Callbacks) {
        callbacks.remove(listener)
    }

    private companion object {
        val CONTAINER_ID = View.generateViewId()
    }
}
