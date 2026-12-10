package proto.media.fiezta.browser

import android.content.Context
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.NavigationListener

class BrowserNavigation internal constructor(private val context: Context, private val hyflex: HyflexBrowser) {

    val url: String?
        get() = hyflex.navigation.url

    val loading: LoadingState
        get() = hyflex.navigation.loading

    val canGoBack: Boolean
        get() = hyflex.navigation.canGoBack()

    val canGoForward: Boolean
        get() = hyflex.navigation.canGoForward()

    fun open(input: String) {
        hyflex.navigation.open(input)
    }

    fun home() = open(BrowserSettings.getHomeUrl(context))

    fun back() = hyflex.navigation.goBack()

    fun forward() = hyflex.navigation.goForward()

    fun reload() = hyflex.navigation.reload()

    fun stop() = hyflex.navigation.stop()

    fun addListener(listener: NavigationListener) = hyflex.navigation.addListener(listener)

    fun removeListener(listener: NavigationListener) = hyflex.navigation.removeListener(listener)
}
