package proto.media.fiezta.browser.car.safety.ui

import android.support.v4.app.FragmentManager
import proto.media.fiezta.browser.car.CAR_BROWSER_LOG_TAG
import proto.media.fiezta.browser.car.R
import timber.log.Timber

class SafetyWarningScreen(
    private val fragmentManager: () -> FragmentManager,
    private val appInfo: () -> String,
    private val isAdded: () -> Boolean,
    private val isEnabled: () -> Boolean,
    private val onShown: () -> Unit,
    private val onHidden: () -> Unit,
    private val onClosed: () -> Unit
) {

    var isOpen = false
        private set

    private var accepted = false

    fun onParkingBrake(engaged: Boolean) {
        Timber.tag(CAR_BROWSER_LOG_TAG).d("parking brake engaged=$engaged warningAccepted=$accepted")
        if (!engaged && !accepted && isEnabled()) show() else hide()
    }

    fun accept() {
        accepted = true
        hide()
    }

    private fun show() {
        if (!isAdded()) return
        isOpen = true
        val manager = fragmentManager()
        val warning = manager.findFragmentByTag(FRAGMENT_TAG) as SafetyWarningFragment?
            ?: SafetyWarningFragment.newInstance(appInfo())
        manager.beginTransaction()
            .replace(R.id.overlay_container, warning, FRAGMENT_TAG)
            .setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
            .commitNow()
        onShown()
    }

    private fun hide() {
        if (!isOpen) return
        if (isAdded()) {
            onHidden()
            val manager = fragmentManager()
            val warning = manager.findFragmentByTag(FRAGMENT_TAG)
            if (warning != null) {
                isOpen = false
                manager.beginTransaction()
                    .remove(warning)
                    .setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
                    .commitAllowingStateLoss()
            }
        }
        onClosed()
    }

    private companion object {
        const val FRAGMENT_TAG = "safety"
    }
}
