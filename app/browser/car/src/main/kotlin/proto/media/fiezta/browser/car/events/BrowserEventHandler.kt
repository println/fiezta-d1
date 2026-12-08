package proto.media.fiezta.browser.car.events

import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.support.plugins.model.CarEvent as PluginEvent
import timber.log.Timber

class BrowserEventHandler(private val browser: FieztaBrowser) : CarEventHandler {

    var onShortcut: (CarEvent) -> Unit = {}
    var nativeFullscreenByDefault: () -> Boolean = { false }

    private val media get() = browser.hyflex.media
    private val page get() = browser.hyflex.page

    override fun handle(event: CarEvent) {
        when (event) {
            CarEvent.LEFT -> toPlugin(PluginEvent.LEFT) { browser.sendKey(KeyEvent.KEYCODE_DPAD_LEFT) }
            CarEvent.RIGHT -> toPlugin(PluginEvent.RIGHT) { browser.sendKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
            CarEvent.COMMIT -> toPlugin(PluginEvent.COMMIT) { browser.sendKey(KeyEvent.KEYCODE_DPAD_CENTER) }
            CarEvent.SHORTCUT1, CarEvent.SHORTCUT2 -> onShortcut(event)
            CarEvent.MEDIA_NEXT -> toPlugin(PluginEvent.MEDIA_NEXT) { media.nextTrack() }
            CarEvent.MEDIA_PREVIOUS -> toPlugin(PluginEvent.MEDIA_PREVIOUS) { media.previousTrack() }
            CarEvent.MEDIA_SEEK_FORWARD -> toPlugin(PluginEvent.MEDIA_SEEK_FORWARD) { media.seekBy(SEEK_STEP_SECONDS) }
            CarEvent.MEDIA_SEEK_BACKWARD -> toPlugin(PluginEvent.MEDIA_SEEK_BACKWARD) { media.seekBy(-SEEK_STEP_SECONDS) }
            CarEvent.MEDIA_PLAY_PAUSE -> toPlugin(PluginEvent.MEDIA_PLAY_PAUSE) { if (browser.isPlaying) media.pause() else media.play() }
            CarEvent.MEDIA_TOGGLE_FULLSCREEN -> if (page.isVideoFullscreen()) toPlugin(PluginEvent.MEDIA_EXIT_FULLSCREEN) { page.exitFullScreen() } else enterFullscreen(native = false)
            CarEvent.MEDIA_ENTER_FULLSCREEN -> enterFullscreen(native = false)
            CarEvent.MEDIA_ENTER_FULLSCREEN_NATIVE -> enterFullscreen(native = true)
            CarEvent.MEDIA_EXIT_FULLSCREEN -> toPlugin(PluginEvent.MEDIA_EXIT_FULLSCREEN) { if (page.isVideoFullscreen()) page.exitFullScreen() }
        }
    }

    private fun enterFullscreen(native: Boolean) {
        val byDefault = nativeFullscreenByDefault()
        Timber.tag(TAG).d("enter fullscreen native=$native default=$byDefault, already=${page.isVideoFullscreen()}")
        if (native || byDefault) requestNativeFullscreen()
        else toActivatedPlugin(PluginEvent.MEDIA_ENTER_FULLSCREEN) { requestNativeFullscreen() }
    }

    private fun requestNativeFullscreen() {
        if (!page.isVideoFullscreen()) page.requestFullScreen()
    }

    private inline fun toActivatedPlugin(event: PluginEvent, fallback: () -> Unit) {
        if (browser.pluginInjector.handles(event)) browser.hyflex.input.sendKey(KeyEvent.KEYCODE_F10)
        toPlugin(event, fallback)
    }

    private inline fun toPlugin(event: PluginEvent, fallback: () -> Unit) {
        if (browser.pluginInjector.dispatch(event)) {
            Timber.tag(TAG).d("${event.jsName} -> plugin")
            return
        }
        Timber.tag(TAG).d("${event.jsName} -> hyflex")
        fallback()
    }

    private companion object {
        const val SEEK_STEP_SECONDS = 10
        const val TAG = "CarEventBus"
    }
}
