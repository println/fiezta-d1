package proto.media.fiezta.browser.car.events

import java.util.WeakHashMap
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.support.plugins.model.CarEvent as PluginEvent

private class CarEventChannel(browser: FieztaBrowser) {
    val handler = BrowserEventHandler(browser)
    val bus = CarEventBus(handler) { browser.media.isPlaying && !browser.pageNavigatesWithWheel }
}

private val FieztaBrowser.pageNavigatesWithWheel: Boolean
    get() = pluginInjector.handles(PluginEvent.RIGHT) && !pluginInjector.handles(PluginEvent.MEDIA_NEXT)

private val channels = WeakHashMap<FieztaBrowser, CarEventChannel>()

private val FieztaBrowser.channel: CarEventChannel
    get() = channels.getOrPut(this) { CarEventChannel(this) }

val FieztaBrowser.carEvents: CarEventBus
    get() = channel.bus

var FieztaBrowser.nativeFullscreenByDefault: () -> Boolean
    get() = channel.handler.nativeFullscreenByDefault
    set(value) {
        channel.handler.nativeFullscreenByDefault = value
    }

var FieztaBrowser.focusPageForFullscreen: () -> Boolean
    get() = channel.handler.focusPageForFullscreen
    set(value) {
        channel.handler.focusPageForFullscreen = value
    }

var FieztaBrowser.onCarShortcut: (CarEvent) -> Unit
    get() = channel.handler.onShortcut
    set(value) {
        channel.handler.onShortcut = value
    }
