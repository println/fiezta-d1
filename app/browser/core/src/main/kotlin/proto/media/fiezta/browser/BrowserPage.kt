package proto.media.fiezta.browser

import android.content.Context
import android.os.Handler
import android.os.Looper
import proto.media.fiezta.browser.api.ObservableValue
import proto.media.fiezta.browser.api.ValueListener
import proto.media.fiezta.browser.api.PageAspectRatio
import proto.media.fiezta.browser.api.PageDevice
import proto.media.fiezta.browser.api.PageKeyboard
import proto.media.fiezta.browser.api.PageZoom
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageDisplay
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.navigation.NavigationTransaction
import android.graphics.Bitmap
import java.util.concurrent.atomic.AtomicInteger

class BrowserPage internal constructor(context: Context, hyflex: HyflexBrowser, val keyboard: PageKeyboard?) {

    val fullscreen = PageFullscreen(hyflex)

    val adblock = PageAdblock(hyflex)

    val config = PageConfig(context, hyflex)

    val plugins = PagePlugins()

    var zoom: PageZoom? = null
        internal set

    var aspectRatio: PageAspectRatio? = null
        internal set
}

class PageFullscreen internal constructor(private val hyflex: HyflexBrowser) {

    val display: PageDisplay
        get() = hyflex.page.display

    val isFullscreen: Boolean
        get() = display == PageDisplay.FULLSCREEN

    fun enter(commandId: String = CommandIds.next()) = hyflex.page.enterFullscreen(commandId)

    fun exit(commandId: String = CommandIds.next()) = hyflex.page.exitFullscreen(commandId)

    fun addListener(listener: PageListener) = hyflex.page.addListener(listener)

    fun removeListener(listener: PageListener) = hyflex.page.removeListener(listener)
}

class PagePlugins internal constructor() {

    private val listeners = java.util.concurrent.CopyOnWriteArraySet<ValueListener<String>>()

    fun addMessageListener(listener: ValueListener<String>) {
        listeners.add(listener)
    }

    fun removeMessageListener(listener: ValueListener<String>) {
        listeners.remove(listener)
    }

    internal fun deliver(message: String) = listeners.forEach { it.onChanged(message) }
}

class PageAdblock internal constructor(hyflex: HyflexBrowser) {

    val blocked = ObservableValue(0)

    private val counted = AtomicInteger()
    private val main = Handler(Looper.getMainLooper())
    private val publish = Runnable { blocked.value = counted.get() }

    init {
        hyflex.navigation.addListener(object : NavigationListener {
            override fun onRequestBlocked(url: String) {
                counted.incrementAndGet()
                main.removeCallbacks(publish)
                main.post(publish)
            }

            override fun onNavigationStarted(transaction: NavigationTransaction, url: String, favicon: Bitmap?, isErrorDocument: Boolean) {
                counted.set(0)
                main.removeCallbacks(publish)
                blocked.value = 0
            }
        })
    }
}

class PageConfig internal constructor(private val context: Context, private val hyflex: HyflexBrowser) {

    private val host: String?
        get() = HostName.of(hyflex.navigation.url)

    val device: PageDevice
        get() = if (SettingsStorage.isDesktopEnabledForHost(context, host)) PageDevice.DESKTOP else PageDevice.MOBILE

    val adblock: Boolean
        get() = SettingsStorage.isAdBlockEnabledForHost(context, host)

    fun setDevice(device: PageDevice) {
        val host = host ?: return
        SettingsStorage.setDesktopOverride(context, host, device == PageDevice.DESKTOP)
        hyflex.navigation.reload()
    }

    fun setAdblock(enabled: Boolean, reload: Boolean = true) {
        SettingsStorage.setAdBlockOverride(context, host, enabled)
        if (reload) hyflex.navigation.reload()
    }
}
