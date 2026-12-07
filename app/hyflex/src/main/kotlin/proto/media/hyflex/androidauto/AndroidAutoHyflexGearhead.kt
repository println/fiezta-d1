package proto.media.hyflex.androidauto

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import proto.media.hyflex.VideoWebView
import proto.media.hyflex.api.HyflexGearhead
import proto.media.hyflex.api.ObservedCommand
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.api.ScreenTransitionAction
import proto.media.hyflex.errorpage.ErrorPageStyle
import proto.media.hyflex.media.MediaElementEvent
import proto.media.hyflex.rendering.RenderMode
import timber.log.Timber

internal class AndroidAutoHyflexGearhead(
    context: Context,
    carConnection: CarConnectionSignal,
    carModeExit: CarModeExitSignal,
    private val onEnvironmentEnded: () -> Unit,
    private val backgroundPolicy: BackgroundAudioPolicy = BackgroundAudioPolicy()
) : HyflexGearhead {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var state = CarHostState.NO_VIEW
    private var backgroundWindow: BackgroundWindow? = null
    private var screenSpec = DisplaySpec.CAR_DEFAULT
    private val shrinkBackgroundWindow = Runnable {
        backgroundWindow?.resize(screenSpec.shrunkTo(backgroundPolicy.shrunkWidth, backgroundPolicy.shrunkHeight))
    }

    private val transitionGuard = ScreenTransitionGuard(SystemClock::elapsedRealtime, ANDROID_AUTO_PACKAGE)
    private var carConnected = false

    init {
        carModeExit.observe(::onCarModeExit)
        carConnection.observe(::onCarConnectionChanged)
    }

    override val allowsExternalApps: Boolean
        get() = false

    override val errorPageStyle: ErrorPageStyle
        get() = ErrorPageStyle.COMPACT

    override fun creationContext(): Context = backgroundWindow().windowContext

    override fun configure(settings: WebSettings) {
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.loadWithOverviewMode = true
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(settings, false)
            Timber.tag(TAG).d("safe browsing disabled for the car")
        }
    }

    override fun onRenderModeChanged(view: WebView, mode: RenderMode) {
        (view as? VideoWebView)?.keepPageVisible = true
        handler.removeCallbacks(shrinkBackgroundWindow)
        if (mode == RenderMode.BACKGROUND) {
            handler.postDelayed(shrinkBackgroundWindow, backgroundPolicy.shrinkAfterMillis)
        }
    }

    override fun hostWithoutScreen(view: WebView): Context? = perform(CarHostEvent.LEFT_WITHOUT_SCREEN, view)

    override fun onAttachedToScreen(view: WebView, container: ViewGroup, playback: PlaybackSnapshot) {
        val cameFromBackgroundWindow = state == CarHostState.IN_BACKGROUND_WINDOW
        val metrics = container.resources.displayMetrics
        screenSpec = DisplaySpec(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
        backgroundWindow().resize(screenSpec)
        perform(CarHostEvent.ATTACHED_TO_SCREEN, view)
        if (cameFromBackgroundWindow) {
            transitionGuard.armIfPlaying(playback.expectsPlayback, playback.trustedPositionSeconds)
        }
    }

    override fun onViewDestroyed(view: WebView) {
        handler.removeCallbacks(shrinkBackgroundWindow)
        perform(CarHostEvent.VIEW_DESTROYED, view)
    }

    override fun admits(command: ObservedCommand): Boolean {
        val admitted = transitionGuard.admits(command)
        if (!admitted) Timber.tag(TAG).d("${command.kind} from ${command.origin} ignored, it is the automatic pause of the screen attach")
        return admitted
    }

    override fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, playback: PlaybackSnapshot): ScreenTransitionAction {
        if (event != MediaElementEvent.TIME_UPDATE) Timber.tag(TAG).d("element $event at $positionSeconds")
        val action = transitionGuard.onEvent(event, positionSeconds, playback.trustedPositionSeconds)
        if (action != ScreenTransitionAction.None) Timber.tag(TAG).d("$event at $positionSeconds -> $action")
        return action
    }

    override fun onDpadCenterOrTap(view: WebView) {
        view.showCarKeyboardIfInput()
    }

    private fun perform(event: CarHostEvent, view: WebView): Context? {
        val transition = CarHostMachine.next(state, event)
        Timber.tag(TAG).d("$state --$event--> ${transition.state} (${transition.effect})")
        state = transition.state
        return when (transition.effect) {
            CarHostEffect.HOST_IN_BACKGROUND_WINDOW -> hostInBackgroundWindow(view)
            CarHostEffect.RELEASE_BACKGROUND_WINDOW -> {
                releaseBackgroundWindow()
                null
            }
            CarHostEffect.NONE -> null
        }
    }

    private fun hostInBackgroundWindow(view: WebView): Context {
        val window = backgroundWindow()
        window.resize(screenSpec)
        window.host(view)
        return window.windowContext
    }

    private fun backgroundWindow(): BackgroundWindow =
        backgroundWindow ?: BackgroundWindow(appContext, screenSpec).also { backgroundWindow = it }

    private fun releaseBackgroundWindow() {
        backgroundWindow?.release()
        backgroundWindow = null
    }

    private fun onCarConnectionChanged(connected: Boolean) {
        val lost = carConnected && !connected
        if (connected && !carConnected) Timber.tag(TAG).d("car connected")
        carConnected = connected
        if (!lost) return
        Timber.tag(TAG).d("car disconnected")
        onEnvironmentEnded()
    }

    private fun onCarModeExit() {
        Timber.tag(TAG).d("car mode exited")
        onEnvironmentEnded()
    }

    private companion object {
        const val TAG = "HyflexGearhead"
        const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    }
}
