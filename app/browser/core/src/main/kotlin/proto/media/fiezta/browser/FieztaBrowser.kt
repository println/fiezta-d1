package proto.media.fiezta.browser

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import proto.media.fiezta.support.plugins.injection.PluginInjector
import proto.media.fiezta.support.plugins.model.CarEvent
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.search.SearchEngineCatalog
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.pagescripts.PageCallbacks
import proto.media.fiezta.browser.api.BrowserPresence
import proto.media.fiezta.browser.api.PageExtensions
import proto.media.fiezta.browser.api.BrowserStateListener
import proto.media.hyflex.api.BrowserListener
import proto.media.hyflex.api.Presence
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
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
import proto.media.fiezta.browser.plugins.toPageVisibility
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
    val policy: FieztaBrowserPolicy,
    hasPageKeyboard: Boolean
) : KeyInput {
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

    val voice = BrowserVoice()

    val voiceSearch = VoiceSearch(appContext, hyflex, pluginInjector, plugins, voice) { searchEngines }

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
        hyflex.scripts.addBridge(PluginHandlersBridge.NAME, PluginHandlersBridge(pluginInjector, { page.plugins.deliver(it) }, { media.onPluginTrack(it) }))
        hyflex.addListener(object : BrowserListener {
            override fun onPresenceChanged(presence: Presence) = pluginInjector.onPageVisibilityChanged(presence.toPageVisibility())
        })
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

    val media = BrowserMedia(hyflex) { forward, commandId ->
        pluginInjector.dispatch(if (forward) CarEvent.MEDIA_NEXT else CarEvent.MEDIA_PREVIOUS, commandId = commandId)
    }

    val view by lazy { FieztaBrowserView(context, hyflex) }

    fun destroy() = hyflex.destroy()

    val navigation = BrowserNavigation(appContext, hyflex)

    val page = BrowserPage(appContext, hyflex, if (hasPageKeyboard) BridgePageKeyboard(hyflex) else null)

    fun install(extensions: PageExtensions) {
        page.zoom = extensions.zoom
        page.aspectRatio = extensions.aspectRatio
    }

    val presence: BrowserPresence
        get() = hyflex.presence.toBrowserPresence()

    fun addListener(listener: BrowserStateListener) {
        val bridge = object : BrowserListener {
            override fun onPresenceChanged(presence: Presence) = listener.onPresenceChanged(presence.toBrowserPresence())
            override fun onEnvironmentEnded() = listener.onEnvironmentEnded()
            override fun onViewRecreated() = listener.onViewRecreated()
        }
        stateBridges[listener] = bridge
        hyflex.addListener(bridge)
    }

    fun removeListener(listener: BrowserStateListener) {
        stateBridges.remove(listener)?.let(hyflex::removeListener)
    }

    private val stateBridges = mutableMapOf<BrowserStateListener, BrowserListener>()

    private fun Presence.toBrowserPresence() = when (this) {
        Presence.BACKGROUND -> BrowserPresence.BACKGROUND
        Presence.ON_SCREEN -> BrowserPresence.ON_SCREEN
        Presence.FOREGROUND -> BrowserPresence.FOREGROUND
    }

    fun dispatchDpad(keyCode: Int): Boolean {
        val event = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> CarEvent.RIGHT
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> CarEvent.LEFT
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> CarEvent.COMMIT
            else -> return false
        }
        return pluginInjector.dispatch(event, commandId = lastKeyCommandId)
    }

    val keyHandlers = KeyHandlerChain()

    var lastKeyCommandId: String? = null
        private set

    override fun dispatchKey(event: KeyEvent) = dispatchKey(event, CommandIds.next())

    fun dispatchKey(event: KeyEvent, commandId: String) {
        lastKeyCommandId = commandId
        if (!keyHandlers.handle(event)) hyflex.input.dispatch(event)
    }

    var pageCallbacks: PageCallbacks.JSCallbacks? = null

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
            override fun onShowKeyboardFromJS(oldText: String) { main.post { page.keyboard?.field?.value = oldText } }
            override fun onHideKeyboardFromJS() { main.post { page.keyboard?.field?.value = null } }
        }))
    }

    companion object {
        private const val TAG = "FieztaBrowser"
        private const val BLANK_PAGE = "about:blank"
        private const val PAGE_CALLBACKS = "nativecallbacks"

        fun createPhone(context: Context) =
            FieztaBrowser(context, PluginEnv.PHONE, HyflexProfile.PHONE, FieztaBrowserPolicy(context.applicationContext), hasPageKeyboard = false)

        fun createCar(context: Context): FieztaBrowser {
            val appContext = context.applicationContext
            val policy = object : FieztaBrowserPolicy(appContext) {
                override fun initialUrl(): String = BrowserSettings.getHomeUrl(appContext)
            }
            return FieztaBrowser(context, PluginEnv.CAR, HyflexProfile.ANDROID_AUTO, policy, hasPageKeyboard = true).apply { forwardPageCallbacks() }
        }
    }
}
