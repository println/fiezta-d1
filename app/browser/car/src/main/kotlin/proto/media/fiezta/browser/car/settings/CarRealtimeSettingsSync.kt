package proto.media.fiezta.browser.car.settings

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager
import proto.media.fiezta.browser.settings.car.CarBrowserSettings

class CarRealtimeSettingsSync(
    private val context: Context,
    private val onPositionChanged: () -> Unit,
    private val onAutoHideChanged: (Boolean) -> Unit,
    private val onBookmarksBarChanged: (Boolean) -> Unit,
    private val onZoomChanged: (Int) -> Unit
) {

    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            CarBrowserSettings.KEY_CAR_TOOLBAR_POSITION,
            CarBrowserSettings.KEY_CAR_DRIVER_SIDE,
            CarBrowserSettings.KEY_CAR_STEERING_WHEEL_SIDE ->
                onPositionChanged()
            CarBrowserSettings.KEY_CAR_TOOLBAR_AUTO_HIDE ->
                onAutoHideChanged(CarBrowserSettings.isCarToolbarAutoHide(context))
            CarBrowserSettings.KEY_CAR_BOOKMARKS_BAR ->
                onBookmarksBarChanged(CarBrowserSettings.isCarBookmarksBarVisible(context))
            CarBrowserSettings.KEY_ZOOM ->
                onZoomChanged(CarBrowserSettings.getZoomPercent(context))
        }
    }

    fun register() {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregister() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }
}
