package proto.media.fiezta.browser

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.view.KeyEvent
import proto.media.fiezta.support.plugins.injection.PluginInjector
import proto.media.fiezta.support.plugins.model.CarEvent
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.search.SearchEngineCatalog
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.HyflexView
import proto.media.hyflex.media.MediaElementEvent
import proto.media.hyflex.media.fullscreen.PageCallbacks
import proto.media.hyflex.api.BrowserListener
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.api.PlaybackVerdict
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.fiezta.browser.history.BrowsingHistory
import proto.media.fiezta.browser.keys.KeyHandlerChain
import proto.media.fiezta.browser.keys.KeyInput
import proto.media.fiezta.browser.media.BrowserMedia
import proto.media.fiezta.browser.plugins.AndroidPluginLog
import proto.media.fiezta.browser.plugins.AppPlugins
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.plugins.PluginHandlersBridge
import proto.media.fiezta.browser.plugins.toPageStage
import proto.media.fiezta.browser.search.AssetSearchEngineFiles
import proto.media.fiezta.browser.sitedata.BrowserStorageUtils
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.fiezta.browser.sitedata.SiteDataDefaults
import proto.media.fiezta.browser.voice.VoiceSearch
import timber.log.Timber

class FieztaBrowser private constructor(
    context: Context,
    private val env: PluginEnv,
    profile: HyflexProfile,
    val policy: FieztaBrowserPolicy
) : HyflexView(context), KeyInput {
    private val appContext = context.applicationContext
    private val plugins = AppPlugins.source(appContext)

    val searchEngines: SearchEngineSelector by lazy { SearchEngineCatalog.load(AssetSearchEngineFiles(appContext)) }

    val hyflex = HyflexBrowser(appContext, profile).apply {
        this.policy = this@FieztaBrowser.policy
        theme = fieztaTheme(appContext)
        cssVariables = fieztaCssVariables(appContext)
        val posters = fieztaVideoPosters(appContext, theme)
        videoPoster = { posters.random() }
        searchUrl = { query -> searchEngines.fallback.searchUrl(query) }
    }

    val pluginInjector = PluginInjector(
        evaluate = hyflex.scripts::evaluate,
        source = plugins,
        env = env,
        isRequirementMet = { requirement, url ->
            when (requirement) {
                Requirement.ADBLOCK -> SettingsStorage.isAdBlockEnabledForHost(appContext, Uri.parse(url).host)
            }
        },
        isFeatureEnabled = { feature ->
            val (key, default) = plugins.optionKey(feature)
            BrowserSettings.isPluginOptionEnabled(appContext, key, default)
        },
        onEventsCleared = {},
        log = AndroidPluginLog("PluginInjector")
    )

    val voiceSearch = VoiceSearch(appContext, hyflex, pluginInjector, plugins) { searchEngines }

    var onPluginMessage: ((String) -> Unit)? = null

    private var currentDocumentId = ""
    private var lastVisit = ""
    private var lastTitle = Pair("", "")

    var videoNightMode = false
        set(value) {
            field = value
            applyEnhancements()
        }

    private val enhancementWatcher = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in BrowserSettings.ENHANCEMENT_KEYS) applyEnhancements()
    }

    init {
        SiteDataDefaults.seedOnce(appContext)
        hyflex.scripts.addBridge(PluginHandlersBridge.NAME, PluginHandlersBridge(pluginInjector) { onPluginMessage?.invoke(it) })
        hyflex.page.addListener(object : PageListener {
            override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) {
                currentDocumentId = documentId
                pluginInjector.onPageStage(stage.toPageStage(), url)
                if (stage == DocumentStage.COMMITTED) voiceSearch.onDocumentCommitted()
            }

            override fun onTitleChanged(url: String?, title: String) {
                if (url == null || url == BLANK_PAGE) return
                lastTitle = Pair(url, title)
                Timber.tag(TAG).d("history title updated: %s %s", url, title)
                BrowsingHistory.of(appContext).updateLatestTitle(url, title)
            }
        })
        hyflex.media.addListener(object : MediaListener {
            override fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) {
                if (event == MediaElementEvent.LOADED_METADATA || event == MediaElementEvent.PLAYING) applyEnhancements()
            }
        })
        appContext.getSharedPreferences("${appContext.packageName}_preferences", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(enhancementWatcher)
        hyflex.navigation.addListener(object : NavigationListener {
            override fun onPageFinished(url: String?, isErrorDocument: Boolean) {
                if (isErrorDocument || url == null || url == BLANK_PAGE) return
                BrowserStorageUtils.recordHost(appContext, url)
                recordVisit(url)
                hyflex.page.flushCookies()
            }
        })
    }

    val media = BrowserMedia(hyflex)

    fun onEnvironmentEnded(action: () -> Unit) = hyflex.addListener(object : BrowserListener {
        override fun onEnvironmentEnded() = action()
    })

    val isPlaying: Boolean
        get() = hyflex.media.playback.verdict == PlaybackVerdict.PLAYING

    fun dispatchDpad(keyCode: Int): Boolean {
        val event = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> CarEvent.RIGHT
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> CarEvent.LEFT
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> CarEvent.COMMIT
            else -> return false
        }
        return pluginInjector.dispatch(event)
    }

    val keyHandlers = KeyHandlerChain()

    override fun dispatchKey(event: KeyEvent) {
        if (!keyHandlers.handle(event)) hyflex.input.dispatch(event)
    }

    var pageCallbacks: PageCallbacks.JSCallbacks? = null

    fun showIn(slot: ViewGroup) {
        (parent as? ViewGroup)?.removeView(this)
        slot.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        attach(hyflex, slot.context)
    }

    fun removeFromScreen() {
        detach()
        (parent as? ViewGroup)?.removeView(this)
    }

    private fun applyEnhancements() {
        val inCar = env == PluginEnv.CAR
        val matrix = BrowserSettings.videoColorMatrix(appContext, inCar, nightMode = videoNightMode)
        val audioChain = BrowserSettings.audioChainJson(appContext, inCar)
        Timber.tag(TAG).d("enhancements: color matrix %s, audio %s", matrix?.joinToString(" ") ?: "none", audioChain ?: "none")
        hyflex.page.setMediaColorMatrix(matrix)
        hyflex.page.setMediaAudioChain(audioChain)
    }

    private fun recordVisit(url: String) {
        val visit = "$currentDocumentId $url"
        if (visit == lastVisit) return
        lastVisit = visit
        val title = if (lastTitle.first == url) lastTitle.second else hyflex.navigation.title
        Timber.tag(TAG).d("history visit recorded: %s %s", url, title)
        BrowsingHistory.of(appContext).record(url, title)
    }

    private fun forwardPageCallbacks() {
        val main = Handler(Looper.getMainLooper())
        fun forward(call: PageCallbacks.JSCallbacks.() -> Unit) { main.post { pageCallbacks?.call() } }
        hyflex.scripts.addBridge(PAGE_CALLBACKS, PageCallbacks(object : PageCallbacks.JSCallbacks {
            override fun onVideoElementDiscovered() = forward { onVideoElementDiscovered() }
            override fun onFullScreenUnavailable() = forward { onFullScreenUnavailable() }
            override fun onShowKeyboardFromJS(oldText: String) = forward { onShowKeyboardFromJS(oldText) }
            override fun onHideKeyboardFromJS() = forward { onHideKeyboardFromJS() }
        }))
    }

    companion object {
        private const val TAG = "FieztaBrowser"
        private const val BLANK_PAGE = "about:blank"
        private const val PAGE_CALLBACKS = "nativecallbacks"

        fun createPhone(context: Context) =
            FieztaBrowser(context, PluginEnv.PHONE, HyflexProfile.PHONE, FieztaBrowserPolicy(context.applicationContext))

        fun createCar(context: Context): FieztaBrowser {
            val appContext = context.applicationContext
            val policy = object : FieztaBrowserPolicy(appContext) {
                override fun initialUrl(): String = BrowserSettings.getHomeUrl(appContext)
            }
            return FieztaBrowser(context, PluginEnv.CAR, HyflexProfile.ANDROID_AUTO, policy).apply { forwardPageCallbacks() }
        }
    }
}
