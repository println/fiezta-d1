package proto.media.fiezta.browser.car.settings.ui

import android.content.SharedPreferences
import android.preference.PreferenceManager
import android.view.View
import android.widget.Button
import android.widget.TextView
import proto.media.fiezta.browser.bookmarks.BookmarkUrlMatch
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.hyflex.HyflexBrowser
import proto.media.fiezta.browser.PageConfig
import proto.media.fiezta.browser.api.PageDevice
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.settings.car.ToolbarPosition
import proto.media.fiezta.browser.settings.car.ZoomStep
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import timber.log.Timber

class CarSettingsPanel(
    private val panelView: View,
    private val browser: HyflexBrowser,
    private val config: PageConfig,
    private val currentHost: () -> String?,
    private val callbacks: Callbacks
) {

    interface Callbacks {
        fun isFullScreen(): Boolean
        fun toggleFullScreen()
        fun isFavorite(url: String?): Boolean
        fun toggleFavorite(anchor: View, onChanged: () -> Unit)
        fun onAutoFullscreenChanged(enabled: Boolean)
    }

    private val context get() = panelView.context

    private val siteTitle: TextView = panelView.findViewById(R.id.car_settings_site_title)
    private val favoriteButton: Button = panelView.findViewById(R.id.car_settings_favorite_button)
    private val homeButton: Button = panelView.findViewById(R.id.car_settings_home_button)
    private val desktopButton: Button = panelView.findViewById(R.id.car_settings_desktop_button)
    private val adBlockButton: Button = panelView.findViewById(R.id.car_settings_adblock_button)
    private val fullscreenButton: Button = panelView.findViewById(R.id.car_settings_fullscreen_button)
    private val fullscreenAutoButton: Button = panelView.findViewById(R.id.car_settings_fullscreen_auto_button)
    private val fullscreenPageButton: Button = panelView.findViewById(R.id.car_settings_fullscreen_page_button)
    private val fullscreenNativeButton: Button = panelView.findViewById(R.id.car_settings_fullscreen_native_button)
    private val zoomOutButton: Button = panelView.findViewById(R.id.car_settings_zoom_out_button)
    private val zoomInButton: Button = panelView.findViewById(R.id.car_settings_zoom_in_button)
    private val zoomResetButton: Button = panelView.findViewById(R.id.car_settings_zoom_reset_button)
    private val bookmarksBarButton: Button = panelView.findViewById(R.id.car_settings_bookmarks_bar_button)
    private val toolbarAutoHideButton: Button = panelView.findViewById(R.id.car_settings_toolbar_auto_hide_button)
    private val toolbarPositionButtons: Map<String, Button> = mapOf(
        ToolbarPosition.VALUE_DRIVER_SIDE to panelView.findViewById(R.id.car_settings_toolbar_position_driver),
        ToolbarPosition.VALUE_LEFT to panelView.findViewById(R.id.car_settings_toolbar_position_left),
        ToolbarPosition.VALUE_RIGHT to panelView.findViewById(R.id.car_settings_toolbar_position_right),
        ToolbarPosition.VALUE_TOP to panelView.findViewById(R.id.car_settings_toolbar_position_top),
        ToolbarPosition.VALUE_BOTTOM to panelView.findViewById(R.id.car_settings_toolbar_position_bottom)
    )

    private val siteSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (panelView.visibility == View.VISIBLE) refreshSite()
    }

    private val realtimeSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (panelView.visibility != View.VISIBLE) return@OnSharedPreferenceChangeListener
        when (key) {
            CarBrowserSettings.KEY_CAR_TOOLBAR_POSITION -> refreshToolbarPosition()
            CarBrowserSettings.KEY_CAR_TOOLBAR_AUTO_HIDE -> refreshToolbarAutoHide()
            CarBrowserSettings.KEY_CAR_BOOKMARKS_BAR -> refreshBookmarksBar()
            CarBrowserSettings.KEY_ZOOM -> refreshZoom()
            BrowserSettings.KEY_HOME_URL -> refreshHome()
        }
    }

    init {
        favoriteButton.setOnClickListener { callbacks.toggleFavorite(favoriteButton) { refreshFavorite() } }
        homeButton.setOnClickListener { toggleHome() }
        desktopButton.setOnClickListener { toggleDesktopSite() }
        adBlockButton.setOnClickListener { toggleAdBlock() }
        fullscreenButton.setOnClickListener { callbacks.toggleFullScreen() }
        fullscreenAutoButton.setOnClickListener { toggleAutoFullscreen() }
        fullscreenPageButton.setOnClickListener { chooseFullscreenMode(native = false) }
        fullscreenNativeButton.setOnClickListener { chooseFullscreenMode(native = true) }
        zoomOutButton.setOnClickListener { stepZoom(-1) }
        zoomInButton.setOnClickListener { stepZoom(+1) }
        zoomResetButton.setOnClickListener { applyZoom(ZoomStep.DEFAULT) }
        bookmarksBarButton.setOnClickListener {
            CarBrowserSettings.setCarBookmarksBarVisible(context, !CarBrowserSettings.isCarBookmarksBarVisible(context))
        }
        toolbarAutoHideButton.setOnClickListener {
            CarBrowserSettings.setCarToolbarAutoHide(context, !CarBrowserSettings.isCarToolbarAutoHide(context))
        }
        toolbarPositionButtons.forEach { (value, button) ->
            button.setOnClickListener { CarBrowserSettings.setCarToolbarPosition(context, value) }
        }
        SettingsStorage.registerChangeListener(context, siteSettingsListener)
        PreferenceManager.getDefaultSharedPreferences(context).registerOnSharedPreferenceChangeListener(realtimeSettingsListener)
    }

    fun release() {
        SettingsStorage.unregisterChangeListener(context, siteSettingsListener)
        PreferenceManager.getDefaultSharedPreferences(context).unregisterOnSharedPreferenceChangeListener(realtimeSettingsListener)
    }

    fun refresh() {
        siteTitle.text = currentHost().orEmpty()
        refreshFavorite()
        refreshHome()
        refreshSite()
        refreshZoom()
        refreshBookmarksBar()
        refreshToolbarPosition()
        refreshToolbarAutoHide()
    }

    private fun refreshFavorite() {
        val isBookmarked = callbacks.isFavorite(browser.navigation.url)
        favoriteButton.setCompoundDrawablesWithIntrinsicBounds(
            0, if (isBookmarked) R.drawable.ic_car_favorite_filled else R.drawable.ic_car_favorite, 0, 0
        )
        favoriteButton.isActivated = isBookmarked
    }

    private fun refreshHome() {
        homeButton.isEnabled = currentHost() != null
        homeButton.isActivated = isHomeHere()
    }

    private fun refreshSite() {
        val host = currentHost()
        listOf(desktopButton, adBlockButton, fullscreenAutoButton, fullscreenPageButton, fullscreenNativeButton)
            .forEach { it.isEnabled = host != null }
        desktopButton.isActivated = host != null && config.device == PageDevice.DESKTOP
        adBlockButton.isActivated = host != null && config.adblock
        fullscreenButton.isActivated = callbacks.isFullScreen()
        fullscreenAutoButton.isActivated = SettingsStorage.isAutoFullscreenEnabledForHost(context, host)
        val native = SettingsStorage.isNativeFullscreenForHost(context, host)
        fullscreenPageButton.isActivated = host != null && !native
        fullscreenNativeButton.isActivated = host != null && native
    }

    private fun isHomeHere(): Boolean {
        val url = browser.navigation.url ?: return false
        return BookmarkUrlMatch.sameUrl(url, BrowserSettings.getHomeUrl(context))
    }

    private fun toggleHome() {
        val url = browser.navigation.url ?: return
        if (isHomeHere()) return
        Timber.tag(TAG).d("home page -> $url")
        BrowserSettings.setHomeUrl(context, url)
        refreshHome()
        showCarToast(homeButton, context.getString(R.string.car_settings_home_set, browser.navigation.title ?: url))
    }

    private fun toggleDesktopSite() {
        val host = currentHost() ?: return
        val enabled = config.device != PageDevice.DESKTOP
        Timber.tag(TAG).d("desktop site for $host -> $enabled")
        showCarToast(panelView, context.getString(if (enabled) R.string.car_settings_desktop_on else R.string.car_settings_desktop_off))
        config.setDevice(if (enabled) PageDevice.DESKTOP else PageDevice.MOBILE)
        refreshSite()
    }

    private fun toggleAdBlock() {
        val host = currentHost() ?: return
        val enabled = !config.adblock
        Timber.tag(TAG).d("ad block for $host -> $enabled")
        showCarToast(panelView, context.getString(if (enabled) R.string.car_settings_adblock_on else R.string.car_settings_adblock_off))
        config.setAdblock(enabled)
        refreshSite()
    }

    private fun toggleAutoFullscreen() {
        val host = currentHost() ?: return
        val enabled = !SettingsStorage.isAutoFullscreenEnabledForHost(context, host)
        Timber.tag(TAG).d("auto fullscreen for $host -> $enabled")
        callbacks.onAutoFullscreenChanged(enabled)
        refreshSite()
    }

    private fun chooseFullscreenMode(native: Boolean) {
        val host = currentHost() ?: return
        Timber.tag(TAG).d("fullscreen mode for $host -> ${if (native) "native" else "page"}")
        SettingsStorage.setNativeFullscreen(context, host, native)
        refreshSite()
    }

    private fun stepZoom(direction: Int) {
        applyZoom(ZoomStep.next(CarBrowserSettings.getZoomPercent(context), direction))
    }

    private fun applyZoom(target: Int) {
        CarBrowserSettings.setZoomPercent(context, target)
        refreshZoom()
    }

    private fun refreshZoom() {
        val zoom = CarBrowserSettings.getZoomPercent(context)
        zoomResetButton.text = context.getString(R.string.car_settings_zoom_label, zoom)
        zoomOutButton.isActivated = zoom < ZoomStep.DEFAULT
        zoomResetButton.isActivated = zoom == ZoomStep.DEFAULT
        zoomInButton.isActivated = zoom > ZoomStep.DEFAULT
    }

    private fun refreshBookmarksBar() {
        bookmarksBarButton.isActivated = CarBrowserSettings.isCarBookmarksBarVisible(context)
    }

    private fun refreshToolbarPosition() {
        val stored = CarBrowserSettings.getCarToolbarPosition(context)
        val selected = if (stored in toolbarPositionButtons) stored else ToolbarPosition.VALUE_DRIVER_SIDE
        toolbarPositionButtons.forEach { (value, button) -> button.isActivated = value == selected }
    }

    private fun refreshToolbarAutoHide() {
        toolbarAutoHideButton.isActivated = CarBrowserSettings.isCarToolbarAutoHide(context)
    }

    private companion object {
        const val TAG = "CarSettingsPanel"
    }
}
