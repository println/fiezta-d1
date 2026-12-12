package proto.media.fiezta.browser.car.events

import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.support.plugins.model.CarEvent as PluginEvent
import timber.log.Timber

class BrowserEventHandler(private val browser: FieztaBrowser) : CarEventHandler {

    var onShortcut: (CarEvent) -> Unit = {}
    var nativeFullscreenByDefault: () -> Boolean = { false }
    var focusPageForFullscreen: () -> Boolean = { false }

    private val media get() = browser.hyflex.media
    private val page get() = browser.hyflex.page

    override fun handle(event: CarEvent, commandId: String) {
        when (event) {
            CarEvent.LEFT -> toPlugin(PluginEvent.LEFT, commandId) { browser.sendKey(KeyEvent.KEYCODE_DPAD_LEFT) }
            CarEvent.RIGHT -> toPlugin(PluginEvent.RIGHT, commandId) { browser.sendKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
            CarEvent.COMMIT -> toPlugin(PluginEvent.COMMIT, commandId) { browser.sendKey(KeyEvent.KEYCODE_DPAD_CENTER) }
            CarEvent.SHORTCUT1, CarEvent.SHORTCUT2 -> onShortcut(event)
            CarEvent.MEDIA_NEXT -> toPlugin(PluginEvent.MEDIA_NEXT, commandId) { media.nextTrack(commandId) }
            CarEvent.MEDIA_PREVIOUS -> toPlugin(PluginEvent.MEDIA_PREVIOUS, commandId) { media.previousTrack(commandId) }
            CarEvent.MEDIA_SEEK_FORWARD -> toPlugin(PluginEvent.MEDIA_SEEK_FORWARD, commandId) { media.seekBy(SEEK_STEP_SECONDS, commandId) }
            CarEvent.MEDIA_SEEK_BACKWARD -> toPlugin(PluginEvent.MEDIA_SEEK_BACKWARD, commandId) { media.seekBy(-SEEK_STEP_SECONDS, commandId) }
            CarEvent.MEDIA_PLAY_PAUSE -> toPlugin(PluginEvent.MEDIA_PLAY_PAUSE, commandId) { if (browser.media.isPlaying) media.pause(commandId) else media.play(commandId) }
            CarEvent.MEDIA_TOGGLE_FULLSCREEN -> if (page.isVideoFullscreen()) toPlugin(PluginEvent.MEDIA_EXIT_FULLSCREEN, commandId) { page.exitFullScreen() } else enterFullscreen(native = false, commandId)
            CarEvent.MEDIA_ENTER_FULLSCREEN -> enterFullscreen(native = false, commandId)
            CarEvent.MEDIA_ENTER_FULLSCREEN_NATIVE -> enterFullscreen(native = true, commandId)
            CarEvent.MEDIA_EXIT_FULLSCREEN -> toPlugin(PluginEvent.MEDIA_EXIT_FULLSCREEN, commandId) { if (page.isVideoFullscreen()) page.exitFullScreen() }
        }
    }

    private fun enterFullscreen(native: Boolean, commandId: String) {
        if (!focusPageForFullscreen()) {
            Timber.tag(TAG).d("[$commandId] enter fullscreen skipped: page has no window focus")
            return
        }
        val byDefault = nativeFullscreenByDefault()
        Timber.tag(TAG).d("[$commandId] enter fullscreen native=$native default=$byDefault, already=${page.isVideoFullscreen()}")
        if (native || byDefault) requestNativeFullscreen(commandId)
        else toActivatedPlugin(PluginEvent.MEDIA_ENTER_FULLSCREEN, commandId) { requestNativeFullscreen(commandId) }
    }

    private fun requestNativeFullscreen(commandId: String) {
        if (!page.isVideoFullscreen()) page.requestFullScreen(commandId)
    }

    private inline fun toActivatedPlugin(event: PluginEvent, commandId: String, fallback: () -> Unit) {
        if (browser.pluginInjector.handles(event)) browser.hyflex.input.sendKey(KeyEvent.KEYCODE_F10, commandId = commandId)
        toPlugin(event, commandId, fallback)
    }

    private inline fun toPlugin(event: PluginEvent, commandId: String, fallback: () -> Unit) {
        if (browser.pluginInjector.dispatch(event, commandId = commandId)) {
            Timber.tag(TAG).d("[$commandId] ${event.jsName} -> plugin")
            return
        }
        Timber.tag(TAG).d("[$commandId] ${event.jsName} -> hyflex")
        fallback()
    }

    private companion object {
        const val SEEK_STEP_SECONDS = 10
        const val TAG = "CarEventBus"
    }
}
