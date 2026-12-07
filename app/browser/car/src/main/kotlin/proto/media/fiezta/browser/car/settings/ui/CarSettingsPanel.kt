package proto.media.fiezta.browser.car.settings.ui

import android.content.SharedPreferences
import android.preference.PreferenceManager
import android.view.View
import android.widget.Button
import android.widget.RadioButton
import android.widget.Switch
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.hyflex.HyflexBrowser
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.settings.car.ToolbarPosition
import proto.media.fiezta.browser.settings.car.ZoomStep
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import timber.log.Timber

class CarSettingsPanel(
    private val panelView: View,
    private val browser: HyflexBrowser,
    private val currentHost: () -> String?,
    private val callbacks: Callbacks
) {

    interface Callbacks {
        fun isFullScreen(): Boolean
        fun toggleFullScreen()
        fun isFavorite(url: String?): Boolean
        fun toggleFavorite(anchor: View, onChanged: () -> Unit)
    }

    private val context get() = panelView.context

    private val favoriteButton: Button = panelView.findViewById(R.id.car_settings_favorite_button)
    private val fullscreenButton: Button = panelView.findViewById(R.id.car_settings_fullscreen_button)
    private val zoomOutButton: Button = panelView.findViewById(R.id.car_settings_zoom_out_button)
    private val zoomInButton: Button = panelView.findViewById(R.id.car_settings_zoom_in_button)
    private val zoomResetButton: Button = panelView.findViewById(R.id.car_settings_zoom_reset_button)
    private val desktopSwitch: Switch = panelView.findViewById(R.id.car_settings_desktop_switch)
    private val adBlockSwitch: Switch = panelView.findViewById(R.id.car_settings_adblock_switch)
    private val toolbarPositionRadios: Map<String, RadioButton> = mapOf(
        ToolbarPosition.VALUE_DRIVER_SIDE to panelView.findViewById(R.id.car_settings_toolbar_position_driver),
        ToolbarPosition.VALUE_LEFT to panelView.findViewById(R.id.car_settings_toolbar_position_left),
        ToolbarPosition.VALUE_RIGHT to panelView.findViewById(R.id.car_settings_toolbar_position_right),
        ToolbarPosition.VALUE_TOP to panelView.findViewById(R.id.car_settings_toolbar_position_top),
        ToolbarPosition.VALUE_BOTTOM to panelView.findViewById(R.id.car_settings_toolbar_position_bottom)
    )
    private val toolbarAutoHideSwitch: Switch = panelView.findViewById(R.id.car_settings_toolbar_auto_hide_switch)
    private val bookmarksBarSwitch: Switch = panelView.findViewById(R.id.car_settings_bookmarks_bar_switch)

    private val siteSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (panelView.visibility == View.VISIBLE) {
            refreshHostSwitches()
        }
    }

    private val realtimeSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (panelView.visibility != View.VISIBLE) return@OnSharedPreferenceChangeListener
        when (key) {
            CarBrowserSettings.KEY_CAR_TOOLBAR_POSITION -> refreshToolbarPositionRadios()
            CarBrowserSettings.KEY_CAR_TOOLBAR_AUTO_HIDE -> refreshToolbarAutoHideSwitch()
            CarBrowserSettings.KEY_CAR_BOOKMARKS_BAR -> refreshBookmarksBarSwitch()
            CarBrowserSettings.KEY_ZOOM -> refreshZoomLabel()
        }
    }

    init {
        favoriteButton.setOnClickListener { callbacks.toggleFavorite(favoriteButton) { refreshFavoriteIcon() } }
        fullscreenButton.setOnClickListener { callbacks.toggleFullScreen() }
        zoomOutButton.setOnClickListener { step(-1) }
        zoomInButton.setOnClickListener { step(+1) }
        zoomResetButton.setOnClickListener { resetZoom() }
        desktopSwitch.setOnClickListener { toggleDesktopSite() }
        adBlockSwitch.setOnClickListener { toggleAdBlock() }
        toolbarPositionRadios.forEach { (value, radio) ->
            radio.setOnClickListener { CarBrowserSettings.setCarToolbarPosition(context, value) }
        }
        toolbarAutoHideSwitch.setOnClickListener {
            CarBrowserSettings.setCarToolbarAutoHide(context, toolbarAutoHideSwitch.isChecked)
        }
        bookmarksBarSwitch.setOnClickListener {
            CarBrowserSettings.setCarBookmarksBarVisible(context, bookmarksBarSwitch.isChecked)
        }
        SettingsStorage.registerChangeListener(context, siteSettingsListener)
        PreferenceManager.getDefaultSharedPreferences(context).registerOnSharedPreferenceChangeListener(realtimeSettingsListener)
    }

    fun release() {
        SettingsStorage.unregisterChangeListener(context, siteSettingsListener)
        PreferenceManager.getDefaultSharedPreferences(context).unregisterOnSharedPreferenceChangeListener(realtimeSettingsListener)
    }

    fun refresh() {
        refreshFavoriteIcon()
        refreshFullScreenButton()
        refreshZoomLabel()
        refreshHostSwitches()
        refreshToolbarPositionRadios()
        refreshToolbarAutoHideSwitch()
        refreshBookmarksBarSwitch()
    }

    private fun refreshFavoriteIcon() {
        val isBookmarked = callbacks.isFavorite(browser.navigation.url)
        val icon = if (isBookmarked) R.drawable.ic_car_favorite_filled else R.drawable.ic_car_favorite
        favoriteButton.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0)
        favoriteButton.isActivated = isBookmarked
    }

    private fun refreshFullScreenButton() {
        fullscreenButton.isActivated = callbacks.isFullScreen()
    }

    private fun step(direction: Int) {
        applyZoom(ZoomStep.next(CarBrowserSettings.getZoomPercent(context), direction))
    }

    private fun resetZoom() {
        applyZoom(ZoomStep.DEFAULT)
    }

    private fun applyZoom(target: Int) {
        CarBrowserSettings.setZoomPercent(context, target)
        refreshZoomLabel()
    }

    private fun refreshZoomLabel() {
        val zoom = CarBrowserSettings.getZoomPercent(context)
        zoomResetButton.text = context.getString(R.string.car_settings_zoom_label, zoom)
        zoomOutButton.isActivated = zoom < ZoomStep.DEFAULT
        zoomResetButton.isActivated = zoom == ZoomStep.DEFAULT
        zoomInButton.isActivated = zoom > ZoomStep.DEFAULT
    }

    private fun toggleDesktopSite() {
        val host = currentHost() ?: return
        val enabled = desktopSwitch.isChecked
        Timber.tag(TAG).d("desktop site for $host -> $enabled")
        SettingsStorage.setDesktopOverride(context, host, enabled)
        val message = if (enabled) R.string.car_settings_desktop_on else R.string.car_settings_desktop_off
        showCarToast(panelView, context.getString(message))
        browser.navigation.reload()
    }

    private fun toggleAdBlock() {
        val host = currentHost() ?: return
        val enabled = adBlockSwitch.isChecked
        Timber.tag(TAG).d("ad block for $host -> $enabled")
        SettingsStorage.setAdBlockOverride(context, host, enabled)
        val message = if (enabled) R.string.car_settings_adblock_on else R.string.car_settings_adblock_off
        showCarToast(panelView, context.getString(message))
        browser.navigation.reload()
    }

    private fun refreshHostSwitches() {
        val host = currentHost()
        desktopSwitch.isEnabled = host != null
        adBlockSwitch.isEnabled = host != null
        desktopSwitch.isChecked = host != null && SettingsStorage.isDesktopEnabledForHost(context, host)
        adBlockSwitch.isChecked = host != null && SettingsStorage.isAdBlockEnabledForHost(context, host)
    }

    private fun refreshToolbarPositionRadios() {
        val stored = CarBrowserSettings.getCarToolbarPosition(context)
        val selected = if (stored in toolbarPositionRadios) stored else ToolbarPosition.VALUE_DRIVER_SIDE
        toolbarPositionRadios.forEach { (value, radio) -> radio.isChecked = value == selected }
    }

    private fun refreshToolbarAutoHideSwitch() {
        toolbarAutoHideSwitch.isChecked = CarBrowserSettings.isCarToolbarAutoHide(context)
    }

    private companion object {
        const val TAG = "CarSettingsPanel"
    }

    private fun refreshBookmarksBarSwitch() {
        bookmarksBarSwitch.isChecked = CarBrowserSettings.isCarBookmarksBarVisible(context)
    }
}
