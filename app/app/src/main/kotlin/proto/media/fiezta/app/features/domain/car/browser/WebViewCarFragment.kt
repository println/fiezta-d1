package proto.media.fiezta.app.features.domain.car.browser

import android.content.Context
import android.os.Bundle
import android.view.View
import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.contract.MediaClient
import proto.media.daybreak.dto.MediaEventDto
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.R
import proto.media.fiezta.app.config.wiring.MyApplication
import proto.media.fiezta.app.features.domain.car.player.CarPlayer
import proto.media.fiezta.app.features.domain.core.media.OverlayKey
import proto.media.fiezta.app.shared.search.SearchEngineSource
import proto.media.fiezta.app.support.system.DrmDiagnostics
import proto.media.fiezta.browser.car.CarBrowserFragment
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.HyflexView

class WebViewCarFragment : CarBrowserFragment(), CarPlayer.UiCallbacks, MediaClient {

    private var mediaHandle: ClientHandle? = null

    override val browser: HyflexBrowser
        get() = CarPlayer.browser

    override val searchEngines: SearchEngineSelector by lazy { SearchEngineSource(context!!).selector() }

    override val appInfo: String
        get() = "${getString(R.string.app_name)} v${BuildConfig.VERSION_NAME}"

    override val pageHost: String?
        get() = CarPlayer.host

    override val isPlaying: Boolean
        get() = mediaHandle?.state?.audible == true

    override fun attachBrowser(slot: HyflexView, activity: Context) = CarPlayer.attach(slot, activity, this)

    override fun detachBrowser() = CarPlayer.detach()

    override fun play() {
        mediaHandle?.play()
    }

    override fun pause() {
        mediaHandle?.pause()
    }

    override fun saveState() = CarPlayer.saveState()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (BuildConfig.DEBUG) DrmDiagnostics.log()
        super.onViewCreated(view, savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        MyApplication.mediaServer.connect(this)
    }

    override fun onPause() {
        mediaHandle?.disconnect()
        mediaHandle = null
        super.onPause()
    }

    override fun onConnected(handle: ClientHandle) {
        mediaHandle = handle
    }

    override fun onEvent(event: MediaEventDto) = Unit

    override val acceptsWheelGestures: Boolean
        get() = isResumed

    override val hasWheelOverlay: Boolean
        get() = isVoiceCommandOpen || quickMenu.isOpen

    override fun onWheelGesture(forward: Boolean) {
        if (hasWheelOverlay) return
        if (forward) quickMenu.open() else openVoiceCommand()
    }

    override fun onOverlayKey(key: OverlayKey) {
        when {
            isVoiceCommandOpen -> if (key == OverlayKey.Tap(forward = false)) closeVoiceCommand()
            quickMenu.isOpen -> when (key) {
                is OverlayKey.Tap -> quickMenu.move(key.forward)
                is OverlayKey.Hold, OverlayKey.PlayPause -> quickMenu.confirm()
            }
        }
    }
}
