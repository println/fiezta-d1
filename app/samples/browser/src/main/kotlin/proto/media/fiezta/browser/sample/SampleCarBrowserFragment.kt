package proto.media.fiezta.browser.sample

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import proto.media.fiezta.browser.AppPlugins
import proto.media.fiezta.browser.BrowserPreferences
import proto.media.fiezta.browser.BrowserSettings
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.FieztaBrowserPolicy
import proto.media.fiezta.browser.car.CarBrowserFragment
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.HyflexView
import proto.media.hyflex.api.DefaultHyflexTexts
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.api.HyflexTheme
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.media.fullscreen.PageCallbacks

class SampleCarBrowserFragment : CarBrowserFragment() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val fieztaBrowser: FieztaBrowser by lazy { createBrowser(context!!) }

    override val browser: HyflexBrowser
        get() = fieztaBrowser.hyflex

    override val searchEngines: SearchEngineSelector
        get() = fieztaBrowser.searchEngines

    override val appInfo: String = "Browser Sample"

    override fun attachBrowser(slot: HyflexView, activity: Context) = slot.attach(browser, activity)

    override fun detachBrowser() = Unit

    override fun onUnhandledKeyEvent(event: KeyEvent) = Unit

    override fun onDestroy() {
        browser.destroy()
        super.onDestroy()
    }

    private fun createBrowser(context: Context): FieztaBrowser {
        val created = FieztaBrowser(
            context = context,
            env = PluginEnv.CAR,
            profile = HyflexProfile.ANDROID_AUTO,
            plugins = AppPlugins.source(context),
            preferences = SamplePreferences,
            policy = object : FieztaBrowserPolicy(context) {
                override fun askMicrophone(host: String, answer: (Boolean) -> Unit): Boolean {
                    onMicrophoneRequested(host, answer)
                    return true
                }
            },
            texts = DefaultHyflexTexts,
            theme = HyflexTheme.DARK
        )
        created.hyflex.scripts.addBridge(PAGE_CALLBACKS, PageCallbacks(object : PageCallbacks.JSCallbacks {
            override fun onVideoElementDiscovered() = whenShown { this@SampleCarBrowserFragment.onVideoElementDiscovered() }
            override fun onFullScreenUnavailable() = whenShown { this@SampleCarBrowserFragment.onFullScreenUnavailable() }
            override fun onShowKeyboardFromJS(oldText: String) = whenShown { this@SampleCarBrowserFragment.onShowKeyboardFromJS(oldText) }
            override fun onHideKeyboardFromJS() = whenShown { this@SampleCarBrowserFragment.onHideKeyboardFromJS() }
        }))
        created.hyflex.navigation.addListener(object : NavigationListener {
            override fun onLoadingChanged(state: LoadingState) = whenShown { onPageLoadingChanged(state.isLoading) }
        })
        created.hyflex.navigation.load(BrowserSettings.getHomeUrl(context))
        return created
    }

    private fun whenShown(action: () -> Unit) {
        mainHandler.post { if (view != null) action() }
    }

    private object SamplePreferences : BrowserPreferences {
        override fun isPluginOptionEnabled(key: String, default: Boolean) = default
    }

    private companion object {
        const val PAGE_CALLBACKS = "nativecallbacks"
    }
}
