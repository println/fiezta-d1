package proto.media.hyflex

import proto.media.hyflex.api.RenderGoneResponse
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.HyflexTexts
import proto.media.hyflex.api.BrowserListener
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.api.HyflexTheme
import proto.media.hyflex.css.CssVariables
import proto.media.hyflex.scripts.PageScript
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.scripts.PageScripts
import proto.media.hyflex.scripts.RunAt
import proto.media.hyflex.api.DefaultHyflexTexts
import java.net.URLEncoder
import proto.media.hyflex.api.BrowserSession
import proto.media.hyflex.api.BrowserHistory
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PageDisplay
import proto.media.hyflex.microphone.PageMicrophone
import proto.media.hyflex.microphone.PageSpeechBridge
import proto.media.hyflex.microphone.PageSpeechScript
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebView
import android.widget.FrameLayout
import java.util.concurrent.CopyOnWriteArrayList
import proto.media.hyflex.pagescripts.DocumentBridge
import proto.media.hyflex.pagescripts.DocumentLifecycle
import proto.media.hyflex.pagescripts.NativePageEvents
import proto.media.hyflex.media.playback.PlaybackVerdictObserver
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.errorpage.ErrorPageRenderer
import proto.media.hyflex.errorpage.ErrorPageStyle
import proto.media.hyflex.externalapps.ExternalSchemeHandler
import proto.media.hyflex.externalapps.ExternalFollowUp
import proto.media.hyflex.externalapps.ExternalSchemePolicy
import proto.media.hyflex.externalapps.FallbackTarget
import proto.media.hyflex.externalapps.WindowsAndExternalApps
import proto.media.hyflex.api.ScreenTransitionAction
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.androidauto.AndroidAutoConnectionSignal
import proto.media.hyflex.androidauto.AndroidAutoHyflexGearhead
import proto.media.hyflex.androidauto.AndroidCarModeExitSignal
import proto.media.hyflex.media.playback.AndroidAudioOutputSignal
import proto.media.hyflex.api.ObservedCommand
import proto.media.hyflex.api.ObservedCommandKind
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.api.HyflexGearhead
import proto.media.hyflex.history.HistoryNavigator
import proto.media.hyflex.webviewsetup.WebViewClientHooks
import proto.media.hyflex.webviewsetup.WebViewClients
import proto.media.hyflex.webviewsetup.BrowserSettings
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.media.control.ApplyResult
import proto.media.hyflex.media.control.CommandRuntime
import proto.media.hyflex.media.nowplaying.MediaChannel
import proto.media.hyflex.media.control.MediaCommand
import proto.media.hyflex.media.control.MediaCommands
import proto.media.hyflex.media.control.Pause
import proto.media.hyflex.media.control.Play
import proto.media.hyflex.media.control.RetryPolicy
import proto.media.hyflex.media.control.SeekTo
import proto.media.hyflex.media.control.SkipTrack
import proto.media.hyflex.media.control.Fullscreen
import proto.media.hyflex.media.control.Stop
import proto.media.hyflex.media.control.MediaSessionCommands
import proto.media.hyflex.media.nowplaying.MediaStateReading
import proto.media.hyflex.navigation.AddressResolver
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationOrigin
import proto.media.hyflex.navigation.NavigationState
import proto.media.hyflex.navigation.NavigationTracker
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.PreferencesSchemeStore
import proto.media.hyflex.navigation.RecoveryPolicy
import proto.media.hyflex.navigation.ResolvedAddress
import proto.media.hyflex.navigation.Scheme
import proto.media.hyflex.navigation.SchemeMemory
import proto.media.hyflex.navigation.SchemePolicy
import proto.media.hyflex.pagecapture.PageCapture
import proto.media.hyflex.api.Presence
import proto.media.hyflex.rendering.RenderMode
import proto.media.hyflex.rendering.RenderSurface
import proto.media.hyflex.navigation.recovery.FailureRecovery
import proto.media.hyflex.navigation.recovery.RecoveryHost
import timber.log.Timber

class HyflexBrowser(context: Context, profile: HyflexProfile = HyflexProfile.PHONE) {

    var searchUrl: (String) -> String = { query -> DEFAULT_SEARCH_URL + URLEncoder.encode(query, "UTF-8") }
    var allowUniversalFileAccess: Boolean = false
    var policy: HyflexPolicy = object : HyflexPolicy {}
    var texts: HyflexTexts = DefaultHyflexTexts
    var theme: HyflexTheme = HyflexTheme.DARK

    var videoPoster: () -> Bitmap? = { null }

    var cssVariables: Map<String, String> = emptyMap()
        set(value) {
            field = value
            cssVariablesScript?.remove()
            cssVariablesScript = if (value.isEmpty()) null else scripts.add(CssVariables.script(value), RunAt.DOCUMENT_START)
        }

    private var cssVariablesScript: PageScript? = null

    private val appContext: Context = context.applicationContext
    private val schemeMemory = SchemeMemory(PreferencesSchemeStore(appContext))
    private val recoveryPolicy = RecoveryPolicy()
    private val handler = Handler(Looper.getMainLooper())
    private val navigationListeners = CopyOnWriteArrayList<NavigationListener>()
    private val pageListeners = CopyOnWriteArrayList<PageListener>()
    private val mediaListeners = CopyOnWriteArrayList<MediaListener>()
    private val channel = MediaChannel(mediaListeners, COMMAND_ATTRIBUTION_MILLIS, CommandIds::next, SystemClock::elapsedRealtime)
    private val commands = MediaCommands(
        CommandRuntime(
            applier = { command, script, onResult -> applyMediaCommand(command, script, onResult) },
            scheduler = { delay, action -> handler.postDelayed(action, delay) },
            clock = SystemClock::elapsedRealtime,
            retry = RetryPolicy(COMMAND_RETRY_INTERVAL_MILLIS, COMMAND_RETRY_LIMIT_MILLIS)
        ),
        channel
    )

    private val browserListeners = CopyOnWriteArrayList<BrowserListener>()
    private val gearhead: HyflexGearhead? = when (profile) {
        HyflexProfile.PHONE -> null
        HyflexProfile.ANDROID_AUTO -> AndroidAutoHyflexGearhead(
            appContext,
            AndroidAutoConnectionSignal(appContext),
            AndroidCarModeExitSignal(appContext),
            onEnvironmentEnded = { browserListeners.forEach { it.onEnvironmentEnded() } }
        )
    }

    private val tracker = NavigationTracker()
    private val lifecycle = DocumentLifecycle()
    private val externalHandler = ExternalSchemeHandler(appContext)
    private val externalApps = WindowsAndExternalApps(
        appContext, handler, externalHandler, gearhead?.allowsExternalApps ?: true, navigationListeners
    ) { url -> navigation.open(url) }
    private val bootstrapSource: String by lazy {
        appContext.assets.open(BOOTSTRAP_ASSET).bufferedReader().use { it.readText() }
    }
    private val speechSource: String by lazy {
        appContext.assets.open(SPEECH_ASSET).bufferedReader().use { it.readText() }
    }

    private inner class Hooks : WebViewClientHooks, ChromeHooks {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = handlePageStarted(view, url, favicon)
        override fun onContentPainted(url: String?) {
            if (!currentDocumentIsError) tracker.onContentPainted(url)
        }

        override fun onPageFinished(view: WebView, url: String?) = handlePageFinished(url)
        override fun onVisitedHistoryUpdated(url: String?, isReload: Boolean) = handleVisitedHistory(url, isReload)
        override fun onMainFrameError(url: String, errorCode: Int, description: String) =
            failures.onMainFrameError(url, errorCode, description)

        override fun onMainFrameHttpError(url: String, statusCode: Int) =
            failures.onMainFrameHttpError(url, statusCode)
        override fun onSslError(handler: SslErrorHandler, error: SslError) = failures.onSslError(handler, error)
        override fun shouldBlockRequest(url: String) = shouldBlock(url)
        override fun onMainFrameLink(url: String, isRedirect: Boolean, method: String) =
            handleMainFrameLink(url, isRedirect, method)
        override fun onUnhandledKeyEvent(event: KeyEvent) = pageListeners.forEach { it.onUnhandledKeyEvent(event) }
        override fun onRenderProcessGone(view: WebView) {
            handler.post { recoverFromRenderProcessGone(view) }
        }
        override fun onProgress(percent: Int) {
            lastProgress = percent
            publishLoading()
        }
        override fun onIconReceived(url: String?, icon: Bitmap) {
            if (!currentDocumentIsError) pageListeners.forEach { it.onIconReceived(url, icon) }
        }
        override fun onTitleReceived(url: String?, title: String) {
            if (!currentDocumentIsError) pageListeners.forEach { it.onTitleChanged(url, title) }
        }
        override fun onCreateWindow(view: WebView, isUserGesture: Boolean, resultMsg: Message) =
            externalApps.createWindow(isUserGesture, resultMsg)
        override fun onFullscreenChanged(fullscreen: Boolean) =
            updateDisplay(if (fullscreen) PageDisplay.FULLSCREEN else PageDisplay.NORMAL)
    }

    private val logPrefix = if (profile == HyflexProfile.ANDROID_AUTO) "[car]" else "[phone]"

    private val hooks = Hooks()
    private val historyNavigator = HistoryNavigator({ webView }, { url ->
        applyUserAgentFor(url)
        tracker.expectHistoryTraversal()
    }, { currentDocumentIsError }, logPrefix)
    private val failures = FailureRecovery(
        appContext, { texts }, { theme }, gearhead?.errorPageStyle ?: ErrorPageStyle.DETAILED, handler, tracker,
        schemeMemory, recoveryPolicy, externalHandler, navigationListeners, RecoveryBrowser(), logPrefix
    )

    private inner class RecoveryBrowser : RecoveryHost {
        override val view: WebView? get() = webView
        override fun start(
            origin: NavigationOrigin,
            input: String,
            url: String,
            schemeGuessed: Boolean,
            fellBackToHttp: Boolean,
            recoveryAttempts: Int
        ) = this@HyflexBrowser.start(origin, input, url, schemeGuessed, fellBackToHttp, recoveryAttempts)
        override fun goBack() = navigation.goBack()
        override fun publishLoading() = this@HyflexBrowser.publishLoading()
    }

    internal var webView: VideoWebView? = null
        private set
    private var contextWrapper: MutableContextWrapper? = null
    private var container: ViewGroup? = null

    private var currentDocumentIsError = false
    private var drawnOnScreen = false
    private var cancelFirstDraw: (() -> Unit)? = null
    private var lastProgress = 0
    private var publishedLoading = LoadingState.IDLE
    private val renderRecoveries = mutableListOf<Long>()

    @Volatile
    private var currentHost: String? = null

    val scripts = PageScripts(lifecycle) { webView }

    private val microphone = PageMicrophone(appContext, { policy }, scripts, { navigation.url }) { lifecycle.documentId }

    private val surface = RenderSurface(appContext, gearhead)

    private val verdictObserver = PlaybackVerdictObserver(
        clockMillis = SystemClock::elapsedRealtime,
        scheduleAfter = { delay, action -> handler.postDelayed(action, delay) },
        onVerdictChanged = { snapshot, cause ->
            Timber.tag(TAG).d("$logPrefix $snapshot after $cause")
            channel.onPlaybackVerdict(snapshot)
        }
    )

    val navigation = Navigation()
    val media = Media()
    val page = Page()
    val input = Input()

    init {
        AndroidAudioOutputSignal(appContext).observe(verdictObserver::onAudioOutput)
        val mediaSession = appContext.assets.open(MEDIA_SESSION_ASSET).bufferedReader().use { it.readText() }
        scripts.add(mediaSession + "\n" + bootstrapSource.replace(DOCUMENT_ID_PLACEHOLDER, ""), RunAt.DOCUMENT_START)
        scripts.add(speechSource, RunAt.DOCUMENT_START)
    }

    var presence: Presence = Presence.BACKGROUND
        private set

    internal var chromeClient: HyflexChromeClient? = null
        private set

    fun addListener(listener: BrowserListener) {
        browserListeners.add(listener)
    }

    fun removeListener(listener: BrowserListener) {
        browserListeners.remove(listener)
    }

    fun create(windowContext: Context = appContext, loadInitial: Boolean = true) {
        if (webView == null) createView(windowContext, loadInitial, onScreen = container != null)
    }

    fun destroy() {
        val current = webView ?: return
        failures.reset()
        tracker.abort()
        (current.parent as? ViewGroup)?.removeView(current)
        gearhead?.onViewDestroyed(current)
        verdictObserver.onViewDestroyed()
        leaveScreen()
        current.destroy()
        Timber.tag(TAG).d("$logPrefix WebView destroyed")
        webView = null
        contextWrapper = null
        currentHost = null
        currentDocumentIsError = false
        lifecycle.begin()
        commands.clear("WebView destroyed")
        updatePresence("view destroyed")
        updateDisplay(PageDisplay.NORMAL)
        publishLoading()
    }

    inner class Navigation internal constructor() {

        val url: String?
            get() = webView?.url

        val title: String?
            get() = webView?.title?.takeUnless { it.startsWith(ErrorPageRenderer.TITLE_MARKER) }

        val session: BrowserSession
            get() {
                val pageUrl = webView?.url
                return BrowserSession(
                    url = pageUrl,
                    host = hostOf(pageUrl),
                    title = title,
                    isSecure = pageUrl != null && Scheme.of(pageUrl) == Scheme.HTTPS,
                    isLoading = loading.isLoading,
                    failure = failures.failure,
                    isErrorDocument = currentDocumentIsError
                )
            }

        val loading: LoadingState
            get() =
                if (webView == null || currentDocumentIsError) LoadingState.IDLE
                else LoadingState.of(tracker.current, lastProgress)

        val history: BrowserHistory
            get() = historyNavigator.history

        fun addListener(listener: NavigationListener) {
            navigationListeners.add(listener)
        }

        fun removeListener(listener: NavigationListener) {
            navigationListeners.remove(listener)
        }

        fun load(
            input: String,
            search: ((String) -> String)? = null,
            commandId: String = CommandIds.next(),
            startAtSeconds: Int? = null
        ): NavigationTransaction {
            Timber.tag(TAG).d("$logPrefix [$commandId] load $input, startAt=${startAtSeconds}s")
            commands.clear("new load $commandId")
            channel.command(commandId)
            startAtSeconds?.takeIf { it > 0 }?.let { enqueue(SeekTo.to(commandId, it, waitsForMedia = true)) }
            val address = AddressResolver.resolveDetailed(input, search ?: searchUrl)
            return start(NavigationOrigin.APP, input, initialUrlOf(address), address.schemeGuessed)
        }

        fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>): NavigationTransaction {
            val address = AddressResolver.resolveDetailed(url, searchUrl)
            return start(NavigationOrigin.APP, url, initialUrlOf(address), address.schemeGuessed, headers = additionalHttpHeaders)
        }

        private fun initialUrlOf(address: ResolvedAddress): String =
            SchemePolicy.initialUrl(address, schemeMemory.remembered(hostOf(address.url)))

        fun loadData(data: String, mimeType: String? = null, encoding: String? = null) {
            webView?.loadData(data, mimeType, encoding)
        }

        fun loadDataWithBaseURL(baseUrl: String?, data: String, mimeType: String?, encoding: String?, historyUrl: String?) {
            webView?.loadDataWithBaseURL(baseUrl, data, mimeType, encoding, historyUrl)
        }

        fun open(url: String): NavigationTransaction? {
            if (Scheme.of(url) == null) {
                Timber.tag(TAG).w("$logPrefix refused to open the link; falling back")
                val fallback = policy.fallbackUrl() ?: return null
                return start(NavigationOrigin.APP, fallback, fallback, schemeGuessed = false)
            }
            return start(NavigationOrigin.APP, url, url, schemeGuessed = false)
        }

        fun reload() {
            val pending = tracker.current?.takeUnless { it.isTerminal || it.documentCommitted }
            if (pending != null) {
                start(pending.origin, pending.input, pending.requestedUrl, pending.schemeGuessed, pending.fellBackToHttp)
                return
            }
            val current = webView ?: return
            current.url?.let(::applyUserAgentFor)
            current.reload()
        }

        fun stop() {
            failures.cancel()
            tracker.abort()
            webView?.stopLoading()
            publishLoading()
        }

        fun canGoBack(): Boolean = historyNavigator.canGoBack()

        fun goBack(): Boolean = historyNavigator.goBack()

        fun canGoForward(): Boolean = historyNavigator.canGoForward()

        fun goForward() = historyNavigator.goForward()

        fun goTo(rawIndex: Int) = historyNavigator.goTo(rawIndex)

        fun clearHistory() {
            webView?.clearHistory()
        }

        fun pinToHttps(host: String?) = schemeMemory.pinToHttps(host)
    }

    inner class Input internal constructor() {

        fun sendKey(keyCode: Int, metaState: Int = 0, commandId: String = CommandIds.next()) {
            val windowFocus = webView?.hasWindowFocus() == true
            val handled = dispatch(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
            dispatch(KeyEvent(0, 0, KeyEvent.ACTION_UP, keyCode, 0, metaState))
            channel.command(commandId)
            val line = "$logPrefix [$commandId] key sent: key=${KeyEvent.keyCodeToString(keyCode)}, windowFocus=$windowFocus, handled=$handled"
            if (windowFocus) Timber.tag(TAG).d(line) else Timber.tag(TAG).w("$line, the page may not take it as a user gesture")
        }

        fun dispatch(event: KeyEvent): Boolean = webView?.dispatchKeyEvent(event) == true
    }

    inner class Media internal constructor() {

        val playback: PlaybackSnapshot
            get() = verdictObserver.snapshot

        val state: MediaState?
            get() = channel.state

        fun addListener(listener: MediaListener) {
            mediaListeners.add(listener)
        }

        fun removeListener(listener: MediaListener) {
            mediaListeners.remove(listener)
        }

        fun play(commandId: String = CommandIds.next()) = enqueue(Play(commandId))

        fun pause(commandId: String = CommandIds.next()) = enqueue(Pause(commandId))

        fun stop(commandId: String = CommandIds.next()) = enqueue(Stop(commandId))

        fun seekTo(seconds: Int, commandId: String = CommandIds.next()) = enqueue(SeekTo.to(commandId, seconds))

        fun seekBy(seconds: Int, commandId: String = CommandIds.next()) = enqueue(SeekTo.by(commandId, seconds))

        fun nextTrack(commandId: String = CommandIds.next()) = enqueue(SkipTrack.next(commandId))

        fun previousTrack(commandId: String = CommandIds.next()) = enqueue(SkipTrack.previous(commandId))

        fun observe(commandId: String = CommandIds.next()) = run("observe", MediaSessionCommands.observe(), commandId)

        fun markInterrupted(commandId: String = CommandIds.next()) = run("markInterrupted", MediaSessionCommands.markInterrupted(), commandId)

        fun resumeIfInterrupted(commandId: String = CommandIds.next()) = run("resumeIfInterrupted", MediaSessionCommands.resumeIfInterrupted(), commandId)

        fun observeCommand(kind: ObservedCommandKind, origin: String): Boolean {
            val command = ObservedCommand(kind, origin, SystemClock.elapsedRealtime())
            if (gearhead?.admits(command) == false) return false
            verdictObserver.onCommand(command)
            return true
        }

        private fun run(name: String, script: String, commandId: String) {
            Timber.tag(TAG).d("$logPrefix [$commandId] media command sent: $name")
            channel.command(commandId)
            scripts.evaluate(script) { handledBy ->
                if (pageHasNoHyflexScript(handledBy)) Timber.tag(TAG).w("$logPrefix [$commandId] media command lost: $name, the page has no Hyflex script yet")
                else Timber.tag(TAG).d("$logPrefix [$commandId] media command received: $name, handledBy=$handledBy")
            }
        }
    }

    inner class Page internal constructor() {

        var display: PageDisplay = PageDisplay.NORMAL
            internal set

        fun enterFullscreen(commandId: String = CommandIds.next()) = enqueue(Fullscreen.enter(commandId))

        fun exitFullscreen(commandId: String = CommandIds.next()) = enqueue(Fullscreen.exit(commandId))

        fun addListener(listener: PageListener) {
            pageListeners.add(listener)
        }

        fun removeListener(listener: PageListener) {
            pageListeners.remove(listener)
        }

        fun enterText(text: String) {
            webView?.enterKeyboardText(text)
        }

        fun sendEnter() {
            webView?.sendKeyboardEnter()
        }

        fun scrollActiveElementIntoView() {
            webView?.scrollActiveElementIntoView()
        }

        fun setAspectRatio(mode: String) {
            webView?.setMediaAspectRatio(mode)
        }

        fun setMediaPosition(position: Int) {
            webView?.setMediaPosition(position)
        }

        fun setMediaColorMatrix(values: FloatArray?) {
            webView?.setMediaColorMatrix(values)
        }

        fun setMediaAudioChain(json: String?) {
            webView?.setMediaAudioChain(json)
        }

        // Chromium only honours requestFullscreen() inside a transient user activation, and a tap
        // on a native View never reaches the page. A key event dispatched into the WebView is an
        // activation triggering event, unlike a synthesized touch, and activates no link. Removing
        // the key makes the control fail silently with "Permissions check failed".
        fun requestFullScreen(commandId: String = CommandIds.next()) {
            val view = webView ?: return
            Timber.tag(TAG).d("$logPrefix [$commandId] fullscreen requested from the page")
            input.sendKey(KeyEvent.KEYCODE_F10, commandId = commandId)
            view.callPage("requestFullScreen")
        }

        fun exitFullScreen() {
            webView?.exitFullScreen()
        }

        fun isVideoFullscreen(): Boolean = webView?.isVideoFullscreen() == true

        fun zoomBy(factor: Float) {
            webView?.zoomBy(factor)
        }

        fun setInitialScale(percent: Int) {
            webView?.setInitialScale(percent)
        }

        fun capture(sizeDp: Float, callback: (ByteArray?) -> Unit) {
            val view = webView ?: return callback(null)
            PageCapture.capture(view, sizeDp, callback)
        }

        fun clearFormData() {
            webView?.clearFormData()
        }

        fun flushCookies() {
            CookieManager.getInstance().flush()
        }
    }

    internal fun attachTo(container: ViewGroup, windowContext: Context) {
        val created = webView ?: createView(windowContext, loadInitial = true, onScreen = true)
        contextWrapper?.baseContext = windowContext
        this.container = container
        val attach = {
            if (this.container === container && webView === created) {
                addTo(container, created)
                gearhead?.onAttachedToScreen(created, container, media.playback)
                surface.apply(created, RenderMode.FOREGROUND)
                publishOnScreenAfterFirstDraw(created)
                created.requestLayout()
            }
        }
        gearhead?.beforeAttachToScreen(created, container, attach) ?: attach()
    }

    internal fun isAttachedTo(view: ViewGroup): Boolean = container === view

    internal fun leaveHiddenScreen(): Boolean {
        if (gearhead == null) return false
        val fullscreen = webView?.isVideoFullscreen() == true
        Timber.tag(TAG).d("$logPrefix screen window hidden, moving the page off screen, fullscreen=$fullscreen")
        if (fullscreen) webView?.exitFullScreen()
        gearhead?.onScreenHidden()
        detachFromScreen()
        return true
    }

    internal fun detachFromScreen() {
        val current = webView
        container = null
        if (current == null) return
        leaveScreen()
        surface.rememberAttachedSize(current)
        (current.parent as? ViewGroup)?.removeView(current)
        hostWithoutScreen(current)
        surface.apply(current, RenderMode.BACKGROUND)
        updatePresence("detached")
    }

    private fun createView(windowContext: Context, loadInitial: Boolean, onScreen: Boolean): VideoWebView {
        val wrapper = MutableContextWrapper(gearhead?.creationContext() ?: windowContext)
        val created = VideoWebView(wrapper)
        contextWrapper = wrapper
        webView = created
        Timber.tag(TAG).d("$logPrefix WebView created")
        configure(created)
        val documentStart = scripts.onViewCreated(created)
        val nativeEvents = NativePageEvents.install(created,
            onDomContentLoaded = { onDocumentStage(lifecycle.documentId, DocumentStage.DOM_READY) },
            onLoad = { onDocumentStage(lifecycle.documentId, DocumentStage.LOADED) })
        Timber.tag(TAG).d("$logPrefix scripts at document start: $documentStart, native page events: $nativeEvents")
        if (!onScreen) hostWithoutScreen(created)
        created.windowFocusListener = { focused ->
            Timber.tag(TAG).d("$logPrefix window focus=$focused, focused view=${created.rootView.findFocus()}")
            updatePresence(if (focused) "window focused" else "window lost focus")
        }
        browserListeners.forEach { it.onViewCreated() }
        surface.apply(created, if (onScreen) RenderMode.FOREGROUND else RenderMode.BACKGROUND, force = true)
        updatePresence("view created")
        if (loadInitial) policy.initialUrl()?.let { navigation.open(it) }
        return created
    }

    private fun hostWithoutScreen(view: VideoWebView) {
        contextWrapper?.baseContext = gearhead?.hostWithoutScreen(view) ?: appContext
    }

    private fun start(
        origin: NavigationOrigin,
        input: String,
        url: String,
        schemeGuessed: Boolean,
        fellBackToHttp: Boolean = false,
        recoveryAttempts: Int = 0,
        headers: Map<String, String> = emptyMap()
    ): NavigationTransaction {
        val current = webView ?: createView(container?.context ?: appContext, loadInitial = false, onScreen = container != null)
        failures.onNavigationStarting(origin)
        Timber.tag(TAG).d("$logPrefix navigate[$origin] $url attempt=$recoveryAttempts")
        val transaction = tracker.begin(origin, input, url, "GET", schemeGuessed, fellBackToHttp, recoveryAttempts)
        applyUserAgentFor(url)
        lastProgress = 0
        if (headers.isEmpty()) current.loadUrl(url) else current.loadUrl(url, headers)
        failures.watchForResponse(transaction)
        publishLoading()
        return transaction
    }

    private fun configure(created: VideoWebView) {
        BrowserSettings.apply(created, allowUniversalFileAccess, policy, gearhead)
        created.carInputHooks = gearhead?.let { g -> { view: WebView -> g.onDpadCenterOrTap(view) } }
        val chrome = HyflexChromeClient()
        chrome.hooks = hooks
        chrome.microphoneRequested = microphone::request
        chrome.videoPoster = { videoPoster() }
        chromeClient = chrome
        created.webViewClient = WebViewClients(hooks)
        created.webChromeClient = chrome
        created.addJavascriptInterface(DocumentBridge(::onDocumentStage, ::onMediaElementEvent, ::onMediaState), DocumentBridge.NAME)
        created.addJavascriptInterface(failures.errorPage.bridge, ErrorPageRenderer.BRIDGE_NAME)
        created.addJavascriptInterface(PageSpeechBridge(microphone::startSpeech, microphone::stopSpeech), PageSpeechScript.BRIDGE_NAME)
        applyUserAgentFor("")
    }

    private fun addTo(container: ViewGroup, view: VideoWebView) {
        (view.parent as? ViewGroup)?.removeView(view)
        container.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun applyUserAgentFor(url: String) {
        val current = webView ?: return
        val pageHost = hostOf(url)
        BrowserSettings.applyUserAgent(appContext, current, policy.prefersDesktop(pageHost), policy.stripWebViewMarker(pageHost))
    }

    private fun hostOf(url: String?): String? = HostName.of(url)

    private fun handlePageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        val address = url ?: ""
        if (failures.takeErrorDocumentPending()) {
            currentDocumentIsError = true
            lifecycle.begin()
            val transaction = tracker.current ?: tracker.begin(NavigationOrigin.PAGE, address, address)
            commands.clear("navigation failed")
            publishLoading()
            navigationListeners.forEach { it.onNavigationStarted(transaction, address, favicon, true) }
            return
        }
        currentDocumentIsError = false
        failures.errorPage.invalidate()
        val transaction = tracker.onPageStarted(address)
        currentHost = hostOf(address)
        val documentId = lifecycle.begin()
        Timber.tag(TAG).d("$logPrefix media loading with document ${documentId.take(8)} at $address")
        publishMediaState(MediaState.loading(documentId))
        verdictObserver.onDocumentCommitted(documentId)
        scripts.onDocumentCommitted()
        view.evaluateJavascript(bootstrapSource.replace(DOCUMENT_ID_PLACEHOLDER, documentId), null)
        microphone.stopSpeech()
        publishLoading()
        navigationListeners.forEach { it.onNavigationStarted(transaction, address, favicon, false) }
        onDocumentStage(documentId, DocumentStage.COMMITTED, address)
    }

    private fun handlePageFinished(url: String?) {
        val isErrorDocument = currentDocumentIsError || tracker.current?.state == NavigationState.FAILED
        if (isErrorDocument) {
            publishLoading()
            navigationListeners.forEach { it.onPageFinished(url, true) }
            return
        }
        val finished = tracker.onPageFinished(url)
        if (finished != null && url != null) {
            SchemePolicy.schemeToRemember(finished, url)?.let { schemeMemory.remember(hostOf(url), it) }
        }
        if (failures.failure !is NavigationFailure.HttpStatus) onDocumentStage(lifecycle.documentId, DocumentStage.LOADED, url)
        publishLoading()
        navigationListeners.forEach { it.onPageFinished(url, false) }
    }

    private fun handleVisitedHistory(url: String?, isReload: Boolean) {
        if (url == null || currentDocumentIsError) return
        val kind = tracker.onUrlCommitted(url, isReload)
        navigationListeners.forEach { it.onUrlChanged(url, kind) }
    }

    private fun shouldBlock(url: String): Boolean {
        if (!policy.isRequestBlocked(url, currentHost)) return false
        navigationListeners.forEach { it.onRequestBlocked(url) }
        return true
    }

    private fun handleMainFrameLink(url: String, isRedirect: Boolean, method: String): Boolean {
        navigationListeners.forEach { it.onMainFrameRequested(url) }
        if (externalApps.isExternal(url)) {
            externalApps.openExternal(url)
            return true
        }
        if (isRedirect) {
            tracker.redirect(url)
        } else {
            failures.watchForResponse(tracker.begin(NavigationOrigin.PAGE, url, url, method))
            applyUserAgentFor(url)
        }
        return false
    }

    private fun publishLoading() {
        val state = navigation.loading
        if (state == publishedLoading) return
        publishedLoading = state
        Timber.tag(TAG).d("$logPrefix loading=${state.isLoading} progress=${state.progress}")
        navigationListeners.forEach { it.onLoadingChanged(state) }
    }

    private fun onMediaElementEvent(documentId: String, event: MediaElementEvent, positionSeconds: Double) {
        if (documentId != lifecycle.documentId) return
        if (webView != null) {
            verdictObserver.onMediaElementEvent(event, positionSeconds, documentId)
            gearhead?.let { resumeAfterScreenTransition(it.onMediaElementEvent(event, positionSeconds, media.playback), documentId) }
        }
        if (event == MediaElementEvent.LOADED_METADATA || event == MediaElementEvent.PLAYING) commands.onMediaReady()
        channel.onMediaElementEvent(event, positionSeconds, documentId)
    }

    private fun onMediaState(reading: MediaStateReading) {
        if (reading.documentId != lifecycle.documentId) return
        publishMediaState(reading.toState())
    }

    private fun publishMediaState(state: MediaState) {
        channel.onReading(state)
        commands.onReading(state)
    }

    private fun enqueue(command: MediaCommand) {
        if (Looper.myLooper() == Looper.getMainLooper()) commands.enqueue(command) else handler.post { commands.enqueue(command) }
    }

    private fun publishOnScreenAfterFirstDraw(view: VideoWebView) {
        leaveScreen()
        val attachedAt = SystemClock.elapsedRealtime()
        val observer = view.viewTreeObserver
        val listener = ViewTreeObserver.OnDrawListener {
            view.post {
                if (cancelFirstDraw == null || webView !== view) return@post
                leaveScreen()
                drawnOnScreen = true
                Timber.tag(TAG).d("$logPrefix first draw on screen ${SystemClock.elapsedRealtime() - attachedAt}ms after attach")
                updatePresence("attached and drawn")
            }
        }
        observer.addOnDrawListener(listener)
        cancelFirstDraw = { if (observer.isAlive) observer.removeOnDrawListener(listener) }
        view.invalidate()
    }

    private fun leaveScreen() {
        cancelFirstDraw?.invoke()
        cancelFirstDraw = null
        drawnOnScreen = false
    }

    private fun updatePresence(reason: String) {
        val view = webView
        val next = Presence.of(view != null && drawnOnScreen, view?.hasWindowFocus() == true)
        if (next == presence) return
        Timber.tag(TAG).d("$logPrefix presence $presence -> $next: $reason")
        presence = next
        browserListeners.forEach { it.onPresenceChanged(next) }
    }

    private fun updateDisplay(display: PageDisplay) {
        if (display == page.display) return
        Timber.tag(TAG).d("$logPrefix display ${page.display} -> $display")
        page.display = display
        commands.onDisplay(display)
        pageListeners.forEach { it.onDisplayChanged(display) }
    }

    private fun applyMediaCommand(command: MediaCommand, script: String, onResult: (ApplyResult) -> Unit) {
        if (command.needsUserActivation) {
            input.sendKey(KeyEvent.KEYCODE_F10, commandId = command.commandId)
        }
        scripts.evaluate(script) { handledBy ->
            if (pageHasNoHyflexScript(handledBy)) Timber.tag(TAG).w("$logPrefix [${command.commandId}] ${command.name} lost, the page has no Hyflex script yet")
            onResult(ApplyResult.from(handledBy))
        }
    }

    private fun pageHasNoHyflexScript(handledBy: String?): Boolean = handledBy == "null"

    private fun resumeAfterScreenTransition(action: ScreenTransitionAction, documentId: String) {
        when (action) {
            ScreenTransitionAction.None -> Unit
            ScreenTransitionAction.Play -> scripts.evaluateFor(MediaSessionCommands.play(), documentId)
            is ScreenTransitionAction.PlayFrom -> {
                scripts.evaluateFor(MediaSessionCommands.seekTo(action.seconds), documentId)
                scripts.evaluateFor(MediaSessionCommands.play(), documentId)
            }
        }
    }

    private fun onDocumentStage(documentId: String, stage: DocumentStage, url: String? = webView?.url) {
        lifecycle.enter(documentId, stage).forEach { entered ->
            scripts.onStage(entered)
            pageListeners.forEach { it.onDocumentStage(entered, documentId, url) }
        }
    }

    private fun recoverFromRenderProcessGone(gone: WebView) {
        if (gone !== webView) return
        val response = policy.onRenderProcessGone()
        Timber.tag(TAG).w("$logPrefix render process gone -> $response")
        val lostUrl = navigation.session.url?.takeUnless { navigation.session.isErrorDocument }
        val attachedContainer = container
        browserListeners.forEach { it.onViewDestroying() }
        destroy()
        browserListeners.forEach { it.onViewDestroyed() }
        val now = SystemClock.elapsedRealtime()
        if (response != RenderGoneResponse.RECREATE || !recoveryPolicy.allowsRenderProcessRecovery(renderRecoveries, now)) {
            Timber.tag(TAG).d("$logPrefix WebView not recreated after the render process died")
            return
        }
        Timber.tag(TAG).d("$logPrefix recreating the WebView, onScreen=${attachedContainer != null}")
        renderRecoveries.add(now)
        val created = createView(attachedContainer?.context ?: appContext, loadInitial = false, onScreen = attachedContainer != null)
        if (attachedContainer != null) {
            contextWrapper?.baseContext = attachedContainer.context
            addTo(attachedContainer, created)
            gearhead?.onAttachedToScreen(created, attachedContainer, media.playback)
            publishOnScreenAfterFirstDraw(created)
            browserListeners.forEach { it.onViewRecreated() }
        }
        (lostUrl ?: policy.initialUrl())?.let { navigation.open(it) }
    }

    companion object {
        fun openOnDevice(context: Context, url: String): Boolean {
            val handler = ExternalSchemeHandler(context)
            return when (val next = ExternalSchemePolicy.followUp(handler.handle(url), FallbackTarget.SYSTEM_BROWSER)) {
                ExternalFollowUp.None -> true
                is ExternalFollowUp.OpenInSystemBrowser -> handler.openInSystemBrowser(next.url)
                else -> false
            }
        }

        private const val TAG = "HyflexBrowser"
        private const val COMMAND_ATTRIBUTION_MILLIS = 10_000L
        private const val COMMAND_RETRY_INTERVAL_MILLIS = 3_000L
        private const val COMMAND_RETRY_LIMIT_MILLIS = 15_000L
        private const val DEFAULT_SEARCH_URL = "https://www.google.com/search?q="
        private const val BOOTSTRAP_ASSET = "hyflex/bootstrap.js"
        private const val MEDIA_SESSION_ASSET = "hyflex/media-session.js"
        private const val SPEECH_ASSET = "hyflex/speech.js"
        private const val DOCUMENT_ID_PLACEHOLDER = "__DOCUMENT_ID__"
    }
}
