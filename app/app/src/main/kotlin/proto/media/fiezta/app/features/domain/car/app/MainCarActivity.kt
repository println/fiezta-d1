package proto.media.fiezta.app.features.domain.car.app

import android.app.ActivityManager
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.R
import proto.media.fiezta.app.features.domain.car.browser.WebViewCarFragment
import proto.media.fiezta.browser.car.projection.CarActivityHost
import timber.log.Timber

class MainCarActivity : CarActivity(), CarActivityHost {

    override val carWindow: Window
        get() = super.c()

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        Timber.tag(TAG).i("car screen created: restored=${bundle != null}")
        setContentView(R.layout.activity_car_main)
        carUiController.statusBarController.hideAppHeader()
        carUiController.statusBarController.hideConnectivityLevel()
        if (bundle == null) {
            supportFragmentManager.beginTransaction().add(R.id.fragment_container, WebViewCarFragment()).commitNow()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean, b1: Boolean) {
        super.onWindowFocusChanged(hasFocus, b1)
        Timber.tag(TAG).d("car window focus: $hasFocus")
    }

    override fun onResume() {
        super.onResume()
        moveTaskToFrontOnFirstDraw(findViewById(R.id.fragment_container))
    }

    private fun moveTaskToFrontOnFirstDraw(container: View) {
        val observer = container.viewTreeObserver
        val listener = object : ViewTreeObserver.OnDrawListener {
            private var drawn = false

            override fun onDraw() {
                if (drawn) return
                drawn = true
                container.post {
                    if (observer.isAlive) observer.removeOnDrawListener(this)
                    moveTaskToFront(container)
                }
            }
        }
        observer.addOnDrawListener(listener)
        container.invalidate()
    }

    private fun moveTaskToFront(container: View) {
        try {
            val task = (getSystemService(ACTIVITY_SERVICE) as ActivityManager).appTasks.firstOrNull {
                val info = it.taskInfo
                info.topActivity?.className == javaClass.name || info.baseActivity?.className == javaClass.name
            }
            Timber.tag(TAG).d("first draw: moving car task to front, found=${task != null}, hasWindowFocus=${container.hasWindowFocus()}")
            task?.moveToFront()
        } catch (e: SecurityException) {
            Timber.tag(TAG).w(e, "could not move car task to front")
        }
    }

    private companion object {
        const val TAG = "MainCarActivity"
    }
}
