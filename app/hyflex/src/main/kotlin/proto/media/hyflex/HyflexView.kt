package proto.media.hyflex

import proto.media.hyflex.api.RenderGoneResponse
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.HyflexTexts
import proto.media.hyflex.api.HyflexListener
import proto.media.hyflex.api.HyflexHost
import proto.media.hyflex.api.HyflexDelegate
import proto.media.hyflex.api.DefaultHyflexTexts
import proto.media.hyflex.navigation.WindowMode
import java.net.URLEncoder
import proto.media.hyflex.api.BrowserSession
import proto.media.hyflex.api.BrowserHistory
import proto.media.hyflex.api.MediaPresence
import proto.media.hyflex.api.MediaState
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
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebView
import android.widget.FrameLayout
import java.util.concurrent.CopyOnWriteArrayList
import proto.media.hyflex.pagescripts.DocumentBridge
import proto.media.hyflex.pagescripts.DocumentLifecycle
import proto.media.hyflex.pagescripts.DocumentStartScript
import proto.media.hyflex.media.PlaybackVerdictObserver
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.pagescripts.ScriptHost
import proto.media.hyflex.errorpage.ErrorPageRenderer
import proto.media.hyflex.errorpage.ErrorPageStyle
import proto.media.hyflex.externalapps.ExternalSchemeHandler
import proto.media.hyflex.externalapps.ExternalFollowUp
import proto.media.hyflex.externalapps.ExternalSchemePolicy
import proto.media.hyflex.externalapps.FallbackTarget
import proto.media.hyflex.externalapps.PopupsAndExternalApps
import proto.media.hyflex.api.GuardAction
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.androidauto.AndroidAutoConnectionSignal
import proto.media.hyflex.androidauto.AndroidAutoHyflexGearhead
import proto.media.hyflex.androidauto.AndroidCarModeExitSignal
import proto.media.hyflex.media.AndroidAudioOutputSignal
import proto.media.hyflex.api.ObservedCommand
import proto.media.hyflex.api.ObservedCommandKind
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.api.HyflexGearhead
import proto.media.hyflex.history.HistoryNavigator
import proto.media.hyflex.webviewsetup.BrowserClientHooks
import proto.media.hyflex.webviewsetup.BrowserClients
import proto.media.hyflex.webviewsetup.BrowserSettings
import proto.media.hyflex.media.MediaElementEvent
import proto.media.hyflex.media.MediaSessionCommands
import proto.media.hyflex.media.MediaStateReading
import proto.media.hyflex.navigation.AddressResolver
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationOrigin
import proto.media.hyflex.navigation.NavigationState
import proto.media.hyflex.navigation.NavigationTracker
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.PreferencesSchemeStore
import proto.media.hyflex.navigation.RecoveryPolicy
import proto.media.hyflex.navigation.Scheme
import proto.media.hyflex.navigation.SchemeMemory
import proto.media.hyflex.navigation.SchemePolicy
import proto.media.hyflex.pagecapture.PageCapture
import proto.media.hyflex.rendering.RenderMode
import proto.media.hyflex.rendering.RenderSurface
import proto.media.hyflex.navigation.recovery.FailureRecovery
import proto.media.hyflex.navigation.recovery.RecoveryHost

class HyflexView(context: Context, profile: HyflexProfile = HyflexProfile.PHONE) {

    var searchUrl: (String) -> String = { query -> DEFAULT_SEARCH_URL + URLEncoder.encode(query, "UTF-8") }
    var windowMode: WindowMode = WindowMode.SAME_TAB
    var allowUniversalFileAccess: Boolean = false
    var host: HyflexHost = object : HyflexHost {}
    var texts: HyflexTexts = DefaultHyflexTexts
    var delegate: HyflexDelegate = object : HyflexDelegate {}

    private val appContext: Context = context.applicationContext
    private val schemeMemory = SchemeMemory(PreferencesSchemeStore(appContext))
    private val recoveryPolicy = RecoveryPolicy()
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<HyflexListener>()
    private val gearhead: HyflexGearhead? = when (profile) {
        HyflexProfile.PHONE -> null
        HyflexProfile.ANDROID_AUTO -> AndroidAutoHyflexGearhead(
            appContext,
            AndroidAutoConnectionSignal(appContext),
            AndroidCarModeExitSignal(appContext),
            onEnvironmentEnded = { listeners.forEach { it.onEnvironmentEnded() } }
        )
    }
    private val bridges = LinkedHashMap<String, Any>()

    private val tracker = NavigationTracker()
    private val lifecycle = DocumentLifecycle()
    private val externalHandler = ExternalSchemeHandler(appContext)
    private val externalApps = PopupsAndExternalApps(
        appContext, handler, externalHandler, { windowMode }, gearhead?.allowsExternalApps ?: true, listeners
    ) { url -> open(url) }
    private val bootstrapSource: String by lazy {
        appContext.assets.open(BOOTSTRAP_ASSET).bufferedReader().use { it.readText() }
    }
    private val mediaSessionSource: String by lazy {
        appContext.assets.open(MEDIA_SESSION_ASSET).bufferedReader().use { it.readText() }
    }
    private val speechSource: String by lazy {
        appContext.assets.open(SPEECH_ASSET).bufferedReader().use { it.readText() }
    }

    private inner class Hooks : BrowserClientHooks, ChromeHooks {
        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = handlePageStarted(view, url, favicon)
        override fun onContentPainted(url: String?) {
            if (!currentDocumentIsError) tracker.onContentPainted(url)
        }

        override fun onPageFinished(view: WebView, url: String?) = handlePageFinished(view, url)
        override fun onVisitedHistoryUpdated(url: String?, isReload: Boolean) = handleVisitedHistory(url, isReload)
        override fun onMainFrameError(url: String, errorCode: Int, description: String) =
            failures.onMainFrameError(url, errorCode, description)

        override fun onMainFrameHttpError(url: String, statusCode: Int) =
            failures.onMainFrameHttpError(url, statusCode)
        override fun onSslError(handler: SslErrorHandler, error: SslError) = failures.onSslError(handler, error)
        override fun shouldBlockRequest(url: String) = shouldBlock(url)
        override fun onMainFrameLink(url: String, isRedirect: Boolean, method: String) =
            handleMainFrameLink(url, isRedirect, method)
        override fun onUnhandledKeyEvent(event: KeyEvent) = handleUnhandledKey(event)
        override fun onRenderProcessGone(view: WebView) = handleRenderProcessGone(view)
        override fun onProgress(percent: Int) = handleProgress(percent)
        override fun onIconReceived(url: String?, icon: Bitmap) {
            if (!currentDocumentIsError) listeners.forEach { it.onIconReceived(url, icon) }
        }
        override fun onCreateWindow(view: WebView, isUserGesture: Boolean, resultMsg: Message) =
            externalApps.createWindow(isUserGesture, resultMsg)
    }

    private val logPrefix = if (profile == HyflexProfile.ANDROID_AUTO) "[car]" else "[phone]"

    private val hooks = Hooks()
    private val historyNavigator = HistoryNavigator({ webView }, { url ->
        applyUserAgentFor(url)
        tracker.expectHistoryTraversal()
    }, { currentDocumentIsError }, logPrefix)
    private val failures = FailureRecovery(
        appContext, { texts }, gearhead?.errorPageStyle ?: ErrorPageStyle.DETAILED, handler, tracker, schemeMemory,
        recoveryPolicy, externalHandler, listeners, RecoveryBrowser(), logPrefix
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
        ) = this@HyflexView.start(origin, input, url, schemeGuessed, fellBackToHttp, recoveryAttempts)
        override fun goBack() = this@HyflexView.goBack()
        override fun publishLoading() = this@HyflexView.publishLoading()
    }
    private var webView: VideoWebView? = null
    private var contextWrapper: MutableContextWrapper? = null
    private var container: ViewGroup? = null

    private var currentDocumentIsError = false
    private var lastProgress = 0
    private var publishedLoading = LoadingState.IDLE
    private var publishedMedia: MediaState? = null
    private val renderRecoveries = mutableListOf<Long>()


    @Volatile
    private var currentHost: String? = null

    val scripts = ScriptHost(lifecycle) { script ->
        val view = webView
        view?.evaluateJavascript(script, null)
        view != null
    }

    private val microphone = PageMicrophone(appContext, { host }, { texts }, { delegate }, scripts, { url }) { lifecycle.documentId }

    private val surface = RenderSurface(appContext, gearhead, listeners)

    val renderMode: RenderMode
        get() = surface.mode

    private val verdictObserver = PlaybackVerdictObserver(
        clockMillis = SystemClock::elapsedRealtime,
        scheduleAfter = { delay, action -> handler.postDelayed(action, delay) },
        onVerdictChanged = { snapshot, cause ->
            Log.d(TAG, "$logPrefix $snapshot after $cause")
            listeners.forEach { it.onPlaybackVerdict(snapshot) }
        }
    )

    init {
        AndroidAudioOutputSignal(appContext).observe(verdictObserver::onAudioOutput)
    }

    val playback: PlaybackSnapshot
        get() = verdictObserver.snapshot

    fun observeCommand(kind: ObservedCommandKind, origin: String): Boolean {
        val command = ObservedCommand(kind, origin, SystemClock.elapsedRealtime())
        if (gearhead?.admits(command) == false) return false
        verdictObserver.onCommand(command)
        return true
    }

    val hasView: Boolean
        get() = webView != null

    val isAttached: Boolean
        get() = container != null

    var chromeClient: HyflexChromeClient? = null
        private set

    val screenView: View?
        get() = webView

    val url: String?
        get() = webView?.url

    val title: String?
        get() = webView?.title?.takeUnless { it.startsWith(ErrorPageRenderer.TITLE_MARKER) }

    val session: BrowserSession
        get() {
            val view = webView
            val pageUrl = view?.url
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

    fun observe(listener: HyflexListener) {
        listeners.add(listener)
    }

    fun removeObserver(listener: HyflexListener) {
        listeners.remove(listener)
    }

    fun addBridge(name: String, bridge: Any) {
        bridges[name] = bridge
        webView?.addJavascriptInterface(bridge, name)
    }

    fun create(windowContext: Context = appContext, loadInitial: Boolean = true) {
        if (webView == null) createView(windowContext, loadInitial, onScreen = container != null)
    }

    private fun createView(windowContext: Context, loadInitial: Boolean, onScreen: Boolean): VideoWebView {
        val wrapper = MutableContextWrapper(gearhead?.creationContext() ?: windowContext)
        val created = VideoWebView(wrapper)
        contextWrapper = wrapper
        webView = created
        Log.d(TAG, "$logPrefix WebView created")
        configure(created)
        val earlyMediaSession = DocumentStartScript.install(created, mediaSessionSource)
        Log.d(TAG, "$logPrefix media session at document start: $earlyMediaSession")
        if (!onScreen) hostWithoutScreen(created)
        listeners.forEach { it.onViewCreated() }
        surface.apply(created, if (onScreen) RenderMode.FOREGROUND else RenderMode.BACKGROUND, force = true)
        if (loadInitial) delegate.initialUrl()?.let { open(it) }
        return created
    }

    fun attach(container: ViewGroup, windowContext: Context) {
        val created = webView ?: createView(windowContext, loadInitial = true, onScreen = true)
        contextWrapper?.baseContext = windowContext
        microphone.screenContext = windowContext
        this.container = container
        addTo(container, created)
        gearhead?.onAttachedToScreen(created, container, playback)
        surface.apply(created, RenderMode.FOREGROUND)
        created.requestLayout()
    }

    fun detach() {
        val current = webView
        container = null
        microphone.screenContext = null
        if (current == null) return
        surface.rememberAttachedSize(current)
        (current.parent as? ViewGroup)?.removeView(current)
        hostWithoutScreen(current)
        surface.apply(current, RenderMode.BACKGROUND)
    }

    private fun hostWithoutScreen(view: VideoWebView) {
        contextWrapper?.baseContext = gearhead?.hostWithoutScreen(view) ?: appContext
    }

    fun destroy() {
        val current = webView ?: return
        failures.reset()
        tracker.abort()
        (current.parent as? ViewGroup)?.removeView(current)
        gearhead?.onViewDestroyed(current)
        verdictObserver.onViewDestroyed()
        current.destroy()
        Log.d(TAG, "$logPrefix WebView destroyed")
        webView = null
        contextWrapper = null
        currentHost = null
        currentDocumentIsError = false
        lifecycle.begin()
        publishLoading()
    }

    fun navigate(input: String, search: ((String) -> String)? = null): NavigationTransaction {
        val address = AddressResolver.resolveDetailed(input, search ?: searchUrl)
        val remembered = schemeMemory.remembered(hostOf(address.url))
        val url = SchemePolicy.initialUrl(address, remembered)
        return start(NavigationOrigin.APP, input, url, address.schemeGuessed)
    }

    fun loadUrl(url: String): NavigationTransaction = navigate(url)

    fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>): NavigationTransaction {
        val address = AddressResolver.resolveDetailed(url, searchUrl)
        val remembered = schemeMemory.remembered(hostOf(address.url))
        val resolvedUrl = SchemePolicy.initialUrl(address, remembered)
        return start(NavigationOrigin.APP, url, resolvedUrl, address.schemeGuessed, headers = additionalHttpHeaders)
    }

    fun loadData(data: String, mimeType: String? = null, encoding: String? = null) {
        webView?.loadData(data, mimeType, encoding)
    }

    fun loadDataWithBaseURL(baseUrl: String?, data: String, mimeType: String?, encoding: String?, historyUrl: String?) {
        webView?.loadDataWithBaseURL(baseUrl, data, mimeType, encoding, historyUrl)
    }

    fun open(url: String): NavigationTransaction? {
        if (Scheme.of(url) == null) {
            Log.w(TAG, "$logPrefix refused to open $url; falling back")
            return openFallback()
        }
        return start(NavigationOrigin.APP, url, url, schemeGuessed = false)
    }

    private fun openFallback(): NavigationTransaction? {
        val fallback = delegate.fallbackUrl() ?: return null
        return start(NavigationOrigin.APP, fallback, fallback, schemeGuessed = false)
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

    fun stopLoading() {
        failures.cancel()
        tracker.abort()
        webView?.stopLoading()
        publishLoading()
    }

    fun evaluateJavascript(script: String, callback: ((String) -> Unit)? = null) {
        webView?.evaluateJavascript(script, callback?.let { c -> ValueCallback { result -> c(result) } })
    }

    fun clearHistory() {
        webView?.clearHistory()
    }

    fun clearFormData() {
        webView?.clearFormData()
    }

    fun canGoBack(): Boolean = historyNavigator.canGoBack()

    fun goBack(): Boolean = historyNavigator.goBack()

    fun canGoForward(): Boolean = historyNavigator.canGoForward()

    fun goForward() = historyNavigator.goForward()

    fun goToHistoryEntry(rawIndex: Int) = historyNavigator.goTo(rawIndex)

    fun pinToHttps(host: String?) = schemeMemory.pinToHttps(host)

    fun requestFocus(): Boolean = webView?.requestFocus() ?: false

    fun hasFocus(): Boolean = webView?.hasFocus() == true

    fun setOnKeyListener(listener: View.OnKeyListener?) {
        webView?.setOnKeyListener(listener)
    }

    fun setBackgroundColor(color: Int) {
        webView?.setBackgroundColor(color)
    }

    fun mediaPlay() {
        evaluateJavascript(MediaSessionCommands.play())
    }

    fun mediaPause() {
        evaluateJavascript(MediaSessionCommands.pause())
    }

    fun mediaSeekBy(seconds: Int) {
        evaluateJavascript(MediaSessionCommands.seekBy(seconds))
    }

    fun mediaSeekTo(seconds: Int) {
        evaluateJavascript(MediaSessionCommands.seekTo(seconds))
    }

    fun mediaStop() {
        evaluateJavascript(MediaSessionCommands.stop())
    }

    fun mediaNextTrack() {
        evaluateJavascript(MediaSessionCommands.nextTrack())
    }

    fun mediaPreviousTrack() {
        evaluateJavascript(MediaSessionCommands.previousTrack())
    }

    fun observeMedia() {
        evaluateJavascript(MediaSessionCommands.observe())
    }

    fun markMediaInterrupted() {
        evaluateJavascript(MediaSessionCommands.markInterrupted())
    }

    fun resumeMediaIfInterrupted() {
        evaluateJavascript(MediaSessionCommands.resumeIfInterrupted())
    }

    fun isVideoFullscreen(): Boolean = webView?.isVideoFullscreen() == true

    fun exitFullScreen() {
        webView?.exitFullScreen()
    }

    fun bindVideoChrome(nonVideoView: View?, videoContainer: ViewGroup?, loadingView: View?) {
        (chromeClient as? HyflexChromeClient)?.bindViews(nonVideoView, videoContainer, loadingView, webView)
    }

    fun unbindVideoChrome() {
        (chromeClient as? HyflexChromeClient)?.unbindViews()
    }

    fun setInitialScale(percent: Int) {
        webView?.setInitialScale(percent)
    }

    fun zoomBy(factor: Float) {
        webView?.zoomBy(factor)
    }

    fun enterKeyboardText(text: String) {
        val view = webView ?: return
        view.enterKeyboardText(text)
    }

    fun sendKeyboardEnter() {
        val view = webView ?: return
        view.sendKeyboardEnter()
    }

    fun scrollActiveElementIntoView() {
        val view = webView ?: return
        view.scrollActiveElementIntoView()
    }

    fun setAspectRatio(mode: String) {
        val view = webView ?: return
        view.setMediaAspectRatio(mode)
    }

    fun requestFullScreen() {
        val view = webView ?: return
        view.requestMediaFullScreen()
    }

    fun flushCookies() {
        CookieManager.getInstance().flush()
    }

    fun capturePage(sizeDp: Float, callback: (ByteArray?) -> Unit) {
        val view = webView ?: return callback(null)
        PageCapture.capture(view, sizeDp, callback)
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
        Log.d(TAG, "$logPrefix navigate[$origin] $url attempt=$recoveryAttempts")
        val transaction = tracker.begin(origin, input, url, "GET", schemeGuessed, fellBackToHttp, recoveryAttempts)
        applyUserAgentFor(url)
        lastProgress = 0
        if (headers.isEmpty()) current.loadUrl(url) else current.loadUrl(url, headers)
        failures.watchForResponse(transaction)
        publishLoading()
        return transaction
    }

    private fun configure(created: VideoWebView) {
        BrowserSettings.apply(created, allowUniversalFileAccess, host, gearhead)
        created.carInputHooks = gearhead?.let { g -> { view: WebView -> g.onDpadCenterOrTap(view) } }
        val chrome = HyflexChromeClient()
        chrome.hooks = hooks
        chrome.microphoneRequested = microphone::request
        chromeClient = chrome
        created.webViewClient = BrowserClients(hooks)
        created.webChromeClient = chrome
        created.addJavascriptInterface(DocumentBridge(::onDocumentStage, ::onMediaElementEvent, ::onMediaState), DocumentBridge.NAME)
        created.addJavascriptInterface(failures.errorPage.bridge, ErrorPageRenderer.BRIDGE_NAME)
        created.addJavascriptInterface(PageSpeechBridge(microphone::startSpeech, microphone::stopSpeech), PageSpeechScript.BRIDGE_NAME)
        bridges.forEach { (name, bridge) -> created.addJavascriptInterface(bridge, name) }
        applyUserAgentFor("")
    }

    private fun addTo(container: ViewGroup, view: VideoWebView) {
        (view.parent as? ViewGroup)?.removeView(view)
        container.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun applyUserAgentFor(url: String) {
        val current = webView ?: return
        val pageHost = hostOf(url)
        BrowserSettings.applyUserAgent(appContext, current, host.prefersDesktop(pageHost), host.stripWebViewMarker())
    }

    private fun hostOf(url: String?): String? = HostName.of(url)

    private fun handlePageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        val address = url ?: ""
        if (failures.takeErrorDocumentPending()) {
            currentDocumentIsError = true
            lifecycle.begin()
            val transaction = tracker.current ?: tracker.begin(NavigationOrigin.PAGE, address, address)
            publishLoading()
            listeners.forEach { it.onNavigationStarted(transaction, address, favicon, true) }
            return
        }
        currentDocumentIsError = false
        failures.errorPage.invalidate()
        val transaction = tracker.onPageStarted(address)
        currentHost = hostOf(address)
        val documentId = lifecycle.begin()
        publishMediaState(MediaState.none(documentId))
        view.evaluateJavascript(mediaSessionSource, null)
        view.evaluateJavascript(bootstrapSource.replace(DOCUMENT_ID_PLACEHOLDER, documentId), null)
        microphone.stopSpeech()
        view.evaluateJavascript(speechSource, null)
        publishLoading()
        listeners.forEach { it.onNavigationStarted(transaction, address, favicon, false) }
        onDocumentStage(documentId, DocumentStage.COMMITTED, address)
    }

    private fun handlePageFinished(view: WebView, url: String?) {
        val isErrorDocument = currentDocumentIsError || tracker.current?.state == NavigationState.FAILED
        if (isErrorDocument) {
            publishLoading()
            listeners.forEach { it.onPageFinished(url, true) }
            return
        }
        val finished = tracker.onPageFinished(url)
        if (finished != null && url != null) {
            SchemePolicy.schemeToRemember(finished, url)?.let { schemeMemory.remember(hostOf(url), it) }
        }
        if (failures.failure !is NavigationFailure.HttpStatus) onDocumentStage(lifecycle.documentId, DocumentStage.LOADED, url)
        publishLoading()
        listeners.forEach { it.onPageFinished(url, false) }
    }

    private fun handleVisitedHistory(url: String?, isReload: Boolean) {
        if (url == null || currentDocumentIsError) return
        val kind = tracker.onUrlCommitted(url, isReload)
        listeners.forEach { it.onUrlChanged(url, kind) }
    }

    private fun shouldBlock(url: String): Boolean {
        if (!host.isRequestBlocked(url, currentHost)) return false
        host.onRequestBlocked(url)
        return true
    }

    private fun handleMainFrameLink(url: String, isRedirect: Boolean, method: String): Boolean {
        listeners.forEach { it.onMainFrameRequested(url) }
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

    private fun handleUnhandledKey(event: KeyEvent) {
        listeners.forEach { it.onUnhandledKeyEvent(event) }
    }

    private fun handleRenderProcessGone(view: WebView) {
        handler.post { recoverFromRenderProcessGone(view) }
    }

    private fun handleProgress(percent: Int) {
        lastProgress = percent
        publishLoading()
    }

    private fun publishLoading() {
        val state = loading
        if (state == publishedLoading) return
        publishedLoading = state
        Log.d(TAG, "$logPrefix loading=${state.isLoading} progress=${state.progress}")
        listeners.forEach { it.onLoadingChanged(state) }
    }

    private fun onMediaElementEvent(documentId: String, event: MediaElementEvent, positionSeconds: Double) {
        if (documentId != lifecycle.documentId) return
        if (webView != null) {
            verdictObserver.onMediaElementEvent(event, positionSeconds, documentId)
            gearhead?.let { resumeAfterScreenTransition(it.onMediaElementEvent(event, positionSeconds, playback), documentId) }
        }
        listeners.forEach { it.onMediaElementEvent(event, positionSeconds, documentId) }
    }

    private fun onMediaState(reading: MediaStateReading) {
        if (reading.documentId != lifecycle.documentId) return
        publishMediaState(reading.toState())
    }

    private fun publishMediaState(state: MediaState) {
        val previous = publishedMedia
        publishedMedia = state
        val hadMedia = previous != null && previous.presence != MediaPresence.NONE
        if (previous == state || (state.presence == MediaPresence.NONE && !hadMedia)) return
        listeners.forEach { it.onMediaStateChanged(state) }
    }

    private fun resumeAfterScreenTransition(action: GuardAction, documentId: String) {
        when (action) {
            GuardAction.None -> Unit
            GuardAction.Play -> scripts.evaluate(MediaSessionCommands.play(), documentId)
            is GuardAction.PlayFrom -> {
                scripts.evaluate(MediaSessionCommands.seekTo(action.seconds), documentId)
                scripts.evaluate(MediaSessionCommands.play(), documentId)
            }
        }
    }

    private fun onDocumentStage(documentId: String, stage: DocumentStage, url: String? = webView?.url) {
        lifecycle.enter(documentId, stage).forEach { entered ->
            listeners.forEach { it.onDocumentStage(entered, documentId, url) }
        }
    }

    private fun recoverFromRenderProcessGone(gone: WebView) {
        if (gone !== webView) return
        val response = delegate.onRenderProcessGone()
        val lostUrl = session.url?.takeUnless { session.isErrorDocument }
        val attachedContainer = container
        listeners.forEach { it.onViewDestroying() }
        destroy()
        listeners.forEach { it.onViewDestroyed() }
        val now = SystemClock.elapsedRealtime()
        if (response != RenderGoneResponse.RECREATE || !recoveryPolicy.allowsRenderProcessRecovery(renderRecoveries, now)) return
        renderRecoveries.add(now)
        val created = createView(attachedContainer?.context ?: appContext, loadInitial = false, onScreen = attachedContainer != null)
        if (attachedContainer != null) {
            contextWrapper?.baseContext = attachedContainer.context
            addTo(attachedContainer, created)
            gearhead?.onAttachedToScreen(created, attachedContainer, playback)
            listeners.forEach { it.onViewRecreated() }
        }
        (lostUrl ?: delegate.initialUrl())?.let { open(it) }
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

        private const val TAG = "HyflexView"
        private const val DEFAULT_SEARCH_URL = "https://www.google.com/search?q="
        private const val BOOTSTRAP_ASSET = "hyflex/bootstrap.js"
        private const val MEDIA_SESSION_ASSET = "hyflex/media-session.js"
        private const val SPEECH_ASSET = "hyflex/speech.js"
        private const val DOCUMENT_ID_PLACEHOLDER = "__DOCUMENT_ID__"
    }
}
