package proto.media.fiezta.browser.car.events

import java.util.WeakHashMap
import proto.media.fiezta.browser.FieztaBrowser

private class CarEventChannel(browser: FieztaBrowser) {
    val handler = BrowserEventHandler(browser)
    val bus = CarEventBus(handler) { browser.isPlaying }
}

private val channels = WeakHashMap<FieztaBrowser, CarEventChannel>()

private val FieztaBrowser.channel: CarEventChannel
    get() = channels.getOrPut(this) { CarEventChannel(this) }

val FieztaBrowser.carEvents: CarEventBus
    get() = channel.bus

var FieztaBrowser.onCarShortcut: (CarEvent) -> Unit
    get() = channel.handler.onShortcut
    set(value) {
        channel.handler.onShortcut = value
    }
