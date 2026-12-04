package proto.media.fiezta.browser.car.settings.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

interface CarSettingsScreen {
    val title: CharSequence

    fun createView(inflater: LayoutInflater, parent: ViewGroup): View

    fun onShown() {}

    fun onHidden() {}

    fun handleBack(): Boolean = false
}
