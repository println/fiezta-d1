package proto.media.fiezta.app.features.domain.car.app

import proto.media.fiezta.browser.car.projection.CarActivityHost
import proto.media.fiezta.browser.car.projection.CarFragment
import android.content.res.Configuration
import android.os.Bundle
import android.support.v4.app.Fragment
import android.support.v4.app.FragmentManager
import android.view.Window
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.R
import proto.media.fiezta.app.features.domain.car.browser.WebViewCarFragment
import timber.log.Timber

class MainCarActivity : CarActivity(), CarActivityHost {
    private var currentFragmentTag: String? = null
    private val fragmentLifecycleCallbacks = object : FragmentManager.FragmentLifecycleCallbacks() {
        override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
            updateStatusBarTitle()
        }
    }
    private val activityCallbacks = mutableSetOf<CarActivityHost.Callbacks>()

    override fun onWindowFocusChanged(hasFocus: Boolean, b1: Boolean) {
        super.onWindowFocusChanged(hasFocus, b1)
        Timber.tag(TAG).d("car window focus: $hasFocus")
        for (next in activityCallbacks) {
            next.onWindowFocusChanged(hasFocus)
        }
    }

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        Timber.tag(TAG).i("car screen created: restored=${bundle != null}")
        setContentView(R.layout.activity_car_main)

        val carUiController = carUiController
        carUiController.statusBarController.hideAppHeader()
        carUiController.statusBarController.hideConnectivityLevel()

        val fragmentManager = supportFragmentManager
        val webViewCarFragment = WebViewCarFragment()

        fragmentManager.beginTransaction()
            .add(R.id.fragment_container, webViewCarFragment, FRAGMENT_MAIN)
            .detach(webViewCarFragment)
            .commitNow()

        switchToFragment(bundle?.getString(CURRENT_FRAGMENT_KEY) ?: FRAGMENT_MAIN)
        supportFragmentManager.registerFragmentLifecycleCallbacks(fragmentLifecycleCallbacks, false)
    }

    override fun onSaveInstanceState(bundle: Bundle) {
        bundle.putString(CURRENT_FRAGMENT_KEY, currentFragmentTag)
        super.onSaveInstanceState(bundle)
    }

    override fun onStart() {
        super.onStart()
        currentFragmentTag?.let(::switchToFragment)
    }

    private fun switchToFragment(tag: String) {
        if (tag == currentFragmentTag) {
            return
        }
        val manager = supportFragmentManager
        val currentFragment = if (currentFragmentTag == null) null else manager.findFragmentByTag(currentFragmentTag)
        val newFragment = manager.findFragmentByTag(tag)
        val transaction = supportFragmentManager.beginTransaction()
        if (currentFragment != null) {
            transaction.detach(currentFragment)
        }
        transaction.attach(newFragment)
        transaction.commit()
        Timber.tag(TAG).d("car fragment $currentFragmentTag -> $tag")
        currentFragmentTag = tag
    }

    private fun updateStatusBarTitle() {
        val fragment = supportFragmentManager.findFragmentByTag(currentFragmentTag) as? CarFragment ?: return
        carUiController.statusBarController.setTitle(fragment.title)
    }

    override val carWindow: Window
        get() = super.c()

    override fun onConfigurationChanged(configuration: Configuration) {
        super.onConfigurationChanged(configuration)
        for (next in activityCallbacks) {
            next.onConfigChanged()
        }
    }

    override fun addActivityCallback(listener: CarActivityHost.Callbacks) {
        activityCallbacks.add(listener)
    }

    override fun removeActivityCallback(listener: CarActivityHost.Callbacks) {
        activityCallbacks.remove(listener)
    }

    companion object {
        private const val TAG = "MainCarActivity"
        private const val FRAGMENT_MAIN = "main"
        private const val CURRENT_FRAGMENT_KEY = "app_current_fragment"
    }
}
