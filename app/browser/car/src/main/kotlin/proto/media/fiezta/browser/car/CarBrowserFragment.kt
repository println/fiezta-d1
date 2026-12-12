package proto.media.fiezta.browser.car

import android.Manifest
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.support.v4.app.Fragment
import android.support.v4.content.ContextCompat
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.AspectRatio
import proto.media.fiezta.browser.api.BrowserPresence
import proto.media.fiezta.browser.api.BrowserStateListener
import proto.media.fiezta.browser.api.ValueListener
import proto.media.fiezta.browser.bookmarks.BookmarkStatus
import proto.media.fiezta.browser.bookmarks.BookmarkUtils
import proto.media.fiezta.browser.car.address.ui.GoToAddressScreen
import proto.media.fiezta.browser.car.bookmarks.ui.BookmarksScreen
import proto.media.fiezta.browser.car.bookmarks.ui.CarFavoritesBar
import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.carEvents
import proto.media.fiezta.browser.car.events.focusPageForFullscreen
import proto.media.fiezta.browser.car.events.nativeFullscreenByDefault
import proto.media.fiezta.browser.car.events.onCarShortcut
import proto.media.fiezta.browser.car.fullscreen.AutoFullscreen
import proto.media.fiezta.browser.car.fullscreen.AutoFullscreenState
import proto.media.fiezta.browser.car.fullscreen.FullscreenControlsPlacement.Box
import proto.media.fiezta.browser.car.fullscreen.ui.FullscreenControls
import proto.media.fiezta.browser.car.gestures.WheelKeyHandler
import proto.media.fiezta.browser.car.keyboard.ui.CarPageKeyboard
import proto.media.fiezta.browser.car.menu.ui.CarQuickMenu
import proto.media.fiezta.browser.car.phonelink.PhoneLinkNotification
import proto.media.fiezta.browser.car.projection.CarActivityHost
import proto.media.fiezta.browser.car.projection.CarInfo
import proto.media.fiezta.browser.car.projection.CarScreen
import proto.media.fiezta.browser.car.prompts.ui.CarConfirmPrompt
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import proto.media.fiezta.browser.car.safety.ui.SafetyWarningFragment
import proto.media.fiezta.browser.car.safety.ui.SafetyWarningScreen
import proto.media.fiezta.browser.car.settings.CarRealtimeSettingsSync
import proto.media.fiezta.browser.car.settings.ui.CarSettingsNavigator
import proto.media.fiezta.browser.car.settings.ui.CarSettingsPanel
import proto.media.fiezta.browser.car.settings.ui.CarSettingsPanelLayout
import proto.media.fiezta.browser.car.toolbar.CarToolbarLayout
import proto.media.fiezta.browser.car.voice.CarSpeechInput
import proto.media.fiezta.browser.car.voice.PendingCommand
import proto.media.fiezta.browser.car.voice.VoiceCommand
import proto.media.fiezta.browser.car.voice.carVoiceCommands
import proto.media.fiezta.browser.car.voice.ui.VoiceOverlay
import proto.media.fiezta.browser.keys.KeyHandlerChain
import proto.media.fiezta.browser.keys.KeyPressHandler
import proto.media.fiezta.browser.media.BrowserMediaListener
import proto.media.fiezta.browser.permissions.MicrophoneChoice
import proto.media.fiezta.browser.permissions.MicrophonePrompt
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.settings.car.ScreenSide
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.fiezta.browser.tabs.BrowserTab
import proto.media.fiezta.browser.tabs.BrowserTabs
import proto.media.fiezta.support.search.SearchEngine
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.HyflexChromeClient
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PlaybackVerdict
import proto.media.hyflex.media.fullscreen.PageCallbacks
import proto.media.hyflex.microphone.PageSpeechErrors
import proto.media.hyflex.microphone.PageSpeechRecognizer
import proto.media.hyflex.navigation.HostName
import timber.log.Timber

abstract class CarBrowserFragment : Fragment(),
    SafetyWarningFragment.FragmentInteractionListener, CarBrowserUi {

    protected abstract val fieztaBrowser: FieztaBrowser
    protected abstract val appInfo: String

    protected val browser: HyflexBrowser get() = fieztaBrowser.hyflex
    private val searchEngines: SearchEngineSelector get() = fieztaBrowser.searchEngines
    private val carContext: Context get() = context!!

    private val pageCallbacks = object : PageCallbacks.JSCallbacks {
        override fun onVideoElementDiscovered() = this@CarBrowserFragment.onVideoElementDiscovered()
        override fun onFullScreenUnavailable() = this@CarBrowserFragment.onFullScreenUnavailable()
        override fun onShowKeyboardFromJS(oldText: String) = Unit
        override fun onHideKeyboardFromJS() = Unit
    }

    private val keyboardField = ValueListener<String?> { text ->
        if (text != null) onShowKeyboardFromJS(text) else onHideKeyboardFromJS()
    }

    private val aspectRatio get() = fieztaBrowser.page.aspectRatio

    private val pluginMessage = ValueListener<String> { message ->
        if (isAdded) showCarToast(toolbar, message)
    }

    private val loadingListener = object : NavigationListener {
        override fun onLoadingChanged(state: LoadingState) = onPageLoadingChanged(state.isLoading)
    }

    private val microphonePrompt = MicrophonePrompt { host, answer ->
        onMicrophoneRequested(host, answer)
    }

    private fun bindToBrowser() {
        fieztaBrowser.view.showIn(webViewSlot)
        fieztaBrowser.pageCallbacks = pageCallbacks
        fieztaBrowser.page.keyboard?.field?.addListener(keyboardField)
        fieztaBrowser.page.plugins.addMessageListener(pluginMessage)
        fieztaBrowser.policy.microphonePrompt = microphonePrompt
        fieztaBrowser.keyHandlers.add(keyHandlers)
        browser.navigation.addListener(loadingListener)
    }

    private fun unbindFromBrowser() {
        browser.navigation.removeListener(loadingListener)
        fieztaBrowser.keyHandlers.remove(keyHandlers)
        fieztaBrowser.policy.microphonePrompt = null
        fieztaBrowser.page.keyboard?.field?.removeListener(keyboardField)
        fieztaBrowser.page.plugins.removeMessageListener(pluginMessage)
        fieztaBrowser.pageCallbacks = null
        fieztaBrowser.view.removeFromScreen()
    }

    protected open val pageHost: String?
        get() = currentHost()

    protected open val isPlaying: Boolean
        get() = browser.media.playback.verdict == PlaybackVerdict.PLAYING

    protected open fun play() = browser.media.play()

    protected open fun pause() = browser.media.pause()

    protected open fun saveState() = Unit

    protected open fun onDpad(keyCode: Int): Boolean = false

    private val autoFullscreen = AutoFullscreen(
        isEnabled = { isAdded && isAutoFullscreenOnHere() },
        currentUrl = { browser.navigation.url },
        request = ::requestAutoFullscreen,
        scheduleAfter = { delay, action -> Handler(Looper.getMainLooper()).postDelayed(action, delay) },
        log = { Timber.tag(CAR_BROWSER_LOG_TAG).d(it) },
        onChanged = {}
    )
    private var autoFullscreenSource: HyflexBrowser? = null
    private var autoFullscreenBrowser: FieztaBrowser? = null
    private val autoFullscreenMedia = object : MediaListener {
        override fun onMediaStateChanged(media: MediaState) {
            val track = "${browser.navigation.url}|${media.metadata.title}"
            autoFullscreen.onMedia(track, media.playback == MediaPlayback.PLAYING, (media.positionSeconds * 1000).toLong())
        }
    }
    private val autoFullscreenPresence = object : BrowserStateListener {
        override fun onPresenceChanged(presence: BrowserPresence) = autoFullscreen.onPresence(presence == BrowserPresence.FOREGROUND)
    }

    private fun listenToPlaybackAdvance() {
        stopListeningToPlaybackAdvance()
        autoFullscreenSource = browser.also { it.media.addListener(autoFullscreenMedia) }
        autoFullscreenBrowser = fieztaBrowser.also { it.addListener(autoFullscreenPresence) }
        autoFullscreen.onPresence(fieztaBrowser.presence == BrowserPresence.FOREGROUND)
    }

    private fun stopListeningToPlaybackAdvance() {
        autoFullscreenSource?.media?.removeListener(autoFullscreenMedia)
        autoFullscreenBrowser?.removeListener(autoFullscreenPresence)
        autoFullscreenSource = null
        autoFullscreenBrowser = null
    }

    protected lateinit var quickMenu: CarQuickMenu
    private lateinit var pendingCommandView: TextView
    private val pendingCommand = PendingCommand()
    private lateinit var focusPrompt: CarDialog
    private val onWindowFocusChanged = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
        Timber.tag(CAR_BROWSER_LOG_TAG).d("car window focus: $hasFocus, pendingCommand=${pendingCommand.isHeld}, autoFullscreen=${autoFullscreen.state}")
        if (!hasFocus) return@OnWindowFocusChangeListener
        focusPrompt.hide()
        onHideKeyboardFromJS()
        runPendingCommand()
    }
    private val voiceCommands by lazy { carVoiceCommands(appLanguageResources) }
    private val speechInput by lazy {
        CarSpeechInput(
            carContext,
            events = { events },
            microphone = { carInfo?.microphone() },
            biasingPhrases = { voiceCommands.phrases },
            language = { appLanguageResources.configuration.locales[0].toLanguageTag() },
            reportState = { fieztaBrowser.voice.report(it) },
            pauseMedia = ::pauseForVoiceInput,
            resumeMedia = { browser.media.resumeIfInterrupted() },
            onWheelLeft = { if (!closeVoiceCommand()) stopVoiceInput(resumeVideo = true) }
        )
    }
    private val safetyWarning = SafetyWarningScreen(
        fragmentManager = { childFragmentManager },
        appInfo = { appInfo },
        isAdded = { isAdded },
        isEnabled = { CarBrowserSettings.isSafetyWarningEnabled(carContext) },
        onShown = {
            webView.visibility = View.GONE
            toolbar.visibility = View.GONE
        },
        onHidden = {
            webView.visibility = View.VISIBLE
            toolbarLayout.show()
        },
        onClosed = { webView.requestFocus() }
    )
    private lateinit var confirmPrompt: CarConfirmPrompt
    private var carInfo: CarInfo? = null
    private val webView: View
        get() = fieztaBrowser.view.pageView!!
    private var webViewBound = false
    private var abandonPageSpeech: (() -> Unit)? = null
    private lateinit var carScreen: CarScreen
    private lateinit var progressBar: ProgressBar
    private lateinit var toolbar: View
    private lateinit var toolbarLayout: CarToolbarLayout
    private var fullScreenToggleFromPanel = false
    private var swallowingVideoTouch = false
    private val panelToggleExpiryRunnable = Runnable { fullScreenToggleFromPanel = false }
    private lateinit var fullscreenControls: FullscreenControls
    private var autoFullscreenCommandId: String? = null
    private var voiceButton: ImageButton? = null
    private lateinit var settingsPanel: CarSettingsPanelLayout
    private lateinit var settingsScreen: View
    private lateinit var settingsScreenTitle: TextView
    private lateinit var settingsNavigator: CarSettingsNavigator
    private lateinit var carSettingsPanel: CarSettingsPanel
    private lateinit var webViewSlot: FrameLayout
    private lateinit var realtimeSettingsSync: CarRealtimeSettingsSync
    private var favoritesBar: CarFavoritesBar? = null
    private lateinit var pageKeyboard: CarPageKeyboard

    private val openSentUrl: (String) -> Unit = { url -> browser.navigation.open(url) }
    private val instanceId = Integer.toHexString(System.identityHashCode(this))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onCreate")
    }

    override fun onAttach(context: Context?) {
        super.onAttach(context)
        context!!.theme.applyStyle(R.style.Theme_Car, true)
        carInfo = CarInfo(context, object : CarInfo.Listener {
            override fun onDriverSide(side: ScreenSide) {
                this@CarBrowserFragment.context?.let { CarBrowserSettings.setCarReportedDriverSide(it, side) }
            }

            override fun onParkingBrake(engaged: Boolean) = safetyWarning.onParkingBrake(engaged)
        }).also { it.connect() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_webview_car, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onViewCreated")

        carScreen = CarScreen(carContext)
        val activityHost = context as CarActivityHost
        webViewSlot = view.findViewById(R.id.web_view_slot)
        progressBar = view.findViewById(R.id.progress_bar)
        bindToBrowser()
        webViewBound = true
        listenToPlaybackAdvance()
        onPageLoadingChanged(browser.navigation.loading.isLoading)
        BrowserTabs.open(BrowserTab.CAR, openSentUrl)
        carScreen.ignoreConfigChanges(
            ActivityInfo.CONFIG_ORIENTATION
                or ActivityInfo.CONFIG_SCREEN_SIZE
                or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
                or ActivityInfo.CONFIG_SCREEN_LAYOUT
                or ActivityInfo.CONFIG_KEYBOARD_HIDDEN
                or ActivityInfo.CONFIG_UI_MODE
                or ActivityInfo.CONFIG_NAVIGATION
                or ActivityInfo.CONFIG_DENSITY
        )

        pageKeyboard = CarPageKeyboard(
            slot = view.findViewById(R.id.page_keyboard_slot),
            page = { fieztaBrowser.page.keyboard },
            pageView = { fieztaBrowser.view.pageView },
            keyboard = carScreen.keyboard()
        )

        activityHost.carWindow.volumeControlStream = AudioManager.STREAM_MUSIC
        view.findViewById<ImageButton>(R.id.back_button).setOnClickListener { goBack() }
        settingsPanel = view.findViewById(R.id.settings_panel)
        settingsPanel.clipToOutline = true
        settingsScreen = view.findViewById(R.id.settings_screen)
        settingsScreenTitle = view.findViewById(R.id.settings_screen_title)
        val settingsScreenBody = view.findViewById<FrameLayout>(R.id.settings_screen_body)
        settingsNavigator = CarSettingsNavigator(
            settingsPanel, view.findViewById(R.id.settings_panel_outside), settingsScreen, settingsScreenBody,
            settingsScreenTitle, LayoutInflater.from(context), mirroredToDriver = { toolbarLayout.mirroredSide == ScreenSide.RIGHT },
            onPanelClosedWhenIdle = { toolbarLayout.scheduleAutoHide() }
        )
        carSettingsPanel = CarSettingsPanel(
            settingsPanel, browser, fieztaBrowser.page.config, { pageHost },
            object : CarSettingsPanel.Callbacks {
                override fun isFullScreen(): Boolean = browser.page.isVideoFullscreen()
                override fun toggleFullScreen() = this@CarBrowserFragment.toggleFullScreen()
                override fun isFavorite(url: String?): Boolean = BookmarkUtils.statusOf(url) != BookmarkStatus.NONE
                override fun toggleFavorite(anchor: View, onChanged: () -> Unit) = toggleBookmark(anchor, onChanged)
            }
        )

        view.findViewById<ImageButton>(R.id.settings_button).setOnClickListener {
            settingsNavigator.togglePanel()
            if (settingsNavigator.isPanelOpen()) {
                carSettingsPanel.refresh()
            }
        }
        view.findViewById<ImageButton>(R.id.settings_panel_close).setOnClickListener { settingsNavigator.closeAll() }
        view.findViewById<ImageButton>(R.id.settings_screen_close).setOnClickListener { settingsNavigator.closeAll() }
        view.findViewById<ImageButton>(R.id.settings_screen_back).setOnClickListener { settingsNavigator.back() }
        view.findViewById<View>(R.id.settings_open_bookmarks).setOnClickListener {
            settingsNavigator.open(
                BookmarksScreen(
                    carContext,
                    currentUrl = { browser.navigation.url },
                    onAddCurrentSite = { BookmarkUtils.addBookmark(browser) },
                    onBookmarkSelected = { url -> browser.navigation.open(url); settingsNavigator.closeAll() }
                )
            )
        }
        view.findViewById<View>(R.id.settings_open_go_to_address).setOnClickListener {
            openSearchScreen(searchEngines.fallback, startWithVoice = false)
        }
        view.findViewById<ImageButton>(R.id.home_button).setOnClickListener { browser.navigation.open(BrowserSettings.getHomeUrl(carContext)) }
        fullscreenControls = FullscreenControls(view.findViewById(R.id.fullscreen_corner_controls), fullscreenControlsHost)
        fieztaBrowser.onCarShortcut = { event -> if (event == CarEvent.SHORTCUT1) quickMenu.open() else openVoiceCommand() }
        fieztaBrowser.nativeFullscreenByDefault = { SettingsStorage.isNativeFullscreenForHost(carContext, currentHost()) }
        fieztaBrowser.focusPageForFullscreen = ::focusPageForFullscreen
        quickMenu = CarQuickMenu(view.findViewById(R.id.quick_menu), events) { item -> item.command?.let(::runCommand) }
        keyHandlers.add(wheelGestures)
        keyHandlers.add(quickMenu)
        keyHandlers.add(voiceCommandKey)
        pendingCommandView = view.findViewById(R.id.car_pending_command)
        focusPrompt = view.findViewById(R.id.focus_prompt)
        view.findViewById<View>(R.id.focus_prompt_ok).setOnClickListener {
            Timber.tag(CAR_BROWSER_LOG_TAG).d("focus prompt ok tapped, hasWindowFocus=${view.hasWindowFocus()}")
            focusPrompt.hide()
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(onWindowFocusChanged)
        promptForFocusOnFirstDraw(view)
        confirmPrompt = CarConfirmPrompt(view.findViewById(R.id.confirm_prompt), events) { webView.requestFocus() }
        view.findViewById<ImageButton>(R.id.refresh_button).setOnClickListener { browser.navigation.reload() }
        val voiceButton = view.findViewById<ImageButton>(R.id.voice_button)
        this.voiceButton = voiceButton
        voiceButton.setOnClickListener { openSearchScreen(searchEngines.forUrl(browser.navigation.url), startWithVoice = true) }

        handleVoiceVisibility()
        toolbar = view.findViewById(R.id.toolbar)
        view.findViewById<View>(R.id.root_layout).addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            fullscreenControls.onLayoutChanged()
        }
        toolbarLayout = CarToolbarLayout(
            view,
            fullscreenControls,
            pageView = { webView },
            isVideoFullscreen = { browser.page.isVideoFullscreen() },
            isOverlayScreenOpen = ::isOverlayScreenOpen
        )
        favoritesBar = CarFavoritesBar(view.findViewById(R.id.car_favorites_bar), isActive = { isAdded && context != null }) { url ->
            browser.navigation.open(url)
        }
        Handler(Looper.getMainLooper()).post {
            aspectRatio?.value?.value?.let(fullscreenControls::check)
            aspectRatio?.reapply()
        }

        bindWebView()
        carScreen.hideAppHeader()
        toolbarLayout.start()

        realtimeSettingsSync = CarRealtimeSettingsSync(
            carContext,
            onPositionChanged = { view.post { toolbarLayout.refreshPlacement(view as ViewGroup) } },
            onAutoHideChanged = { enabled -> view.post { toolbarLayout.setAutoHideEnabled(enabled) } },
            onBookmarksBarChanged = { visible -> view.post { toolbarLayout.setBookmarksBarEnabled(visible) } },
            onZoomChanged = { percent ->
                view.post {
                    val zoom = fieztaBrowser.page.zoom
                    if (zoom != null && percent != zoom.percent.value) {
                        zoom.set(percent)
                        showCarToast(view, getString(R.string.car_settings_zoom_percent, percent))
                    }
                }
            }
        )
        realtimeSettingsSync.register()

    }

    private fun bindWebView() {
        webView.id = R.id.web_view
        val fullScreenVideoView = view!!.findViewById<ViewGroup>(R.id.full_screen_view)
        val chromeClient = fieztaBrowser.view.chromeClient!!
        fieztaBrowser.view.bindVideoChrome(toolbarLayout.webViewContainer, fullScreenVideoView, ProgressBar(context))
        chromeClient.protectedContentAllowed = {
            BrowserSettings.isProtectedContentAllowed(carContext)
        }
        fieztaBrowser.videoNightMode = resources.getBoolean(R.bool.isNight)
        if (fieztaBrowser.videoNightMode) {
            webView.setBackgroundColor(Color.BLACK)
        }
        webView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN && toolbarLayout.canAutoHideNow() && toolbarLayout.isShown()) {
                toolbarLayout.hide()
            }
            false
        }
        webView.setOnKeyListener { _, keyCode, event ->
            if (keyHandlers.handle(event)) return@setOnKeyListener true
            if (event.action == KeyEvent.ACTION_UP) {
                when (keyCode) {
                    KeyEvent.KEYCODE_BACK -> {
                        if (closeVoiceCommand() || closeQuickMenu()) return@setOnKeyListener true
                        if (settingsNavigator.back()) return@setOnKeyListener true
                        if (goBack()) return@setOnKeyListener true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> if (browser.page.isVideoFullscreen()) {
                        toolbarLayout.showBriefly()
                        fullscreenControls.showBriefly()
                        return@setOnKeyListener true
                    }
                }
                false
            } else {
                event.action == KeyEvent.ACTION_DOWN && !browser.page.isVideoFullscreen() && onDpad(keyCode)
            }
        }
        chromeClient.setOnToggledFullscreen(object : HyflexChromeClient.ToggledFullscreenCallback {
            override fun toggledFullscreen(fullscreen: Boolean) = onFullscreenToggled(fullscreen)
        })
        chromeClient.setVideoTouchListener { _, event -> onFullscreenVideoTouch(event) }
    }

    private fun onFullscreenToggled(fullscreen: Boolean) {
        Timber.tag(CAR_BROWSER_LOG_TAG).d("[${fullscreenCommandId()}] fullscreen=$fullscreen: source=${fullscreenSource()}")
        if (fullscreen) {
            carScreen.hideAppHeader()
            carScreen.hideConnectivityLevel()
        }
        if (!isAdded) {
            fullScreenToggleFromPanel = false
            return
        }
        carSettingsPanel.refresh()
        if (fullscreen) showControlsForThisSite()
        autoFullscreen.onDisplay(fullscreen)
        if (fullScreenToggleFromPanel) {
            fullScreenToggleFromPanel = false
            showCarToast(toolbar, getString(if (fullscreen) R.string.car_settings_fullscreen_on else R.string.car_settings_fullscreen_off))
        }
        if (fullscreen) toolbarLayout.onFullscreenEntered() else toolbarLayout.onFullscreenExited()
    }

    private fun showControlsForThisSite() {
        aspectRatio?.reapply()
        fullscreenControls.setAutoFullscreenChecked(isAutoFullscreenOnHere())
        fullscreenControls.setNativeFullscreen(SettingsStorage.isNativeFullscreenForHost(carContext, currentHost()))
        fullscreenControls.setCoverPosition(SettingsStorage.coverPosition(carContext, currentHost()))
        if (autoFullscreen.state == AutoFullscreenState.REQUESTED) showCarToast(toolbar, getString(R.string.car_fullscreen_auto_entered))
    }

    protected val isVoiceCommandOpen: Boolean
        get() = speechInput.isCommandPromptOpen

    protected fun closeVoiceCommand(): Boolean {
        if (!isVoiceCommandOpen) return false
        stopVoiceInput(resumeVideo = true)
        abandonPageSpeech?.invoke()
        abandonPageSpeech = null
        return true
    }

    private var mediaWaiter: BrowserMediaListener? = null

    protected val keyHandlers = KeyHandlerChain()

    private val events
        get() = fieztaBrowser.carEvents

    private val wheelGestures = WheelKeyHandler({ events }, { fieztaBrowser.lastKeyCommandId })

    private val voiceCommandKey = object : KeyPressHandler() {
        override fun onKeyPress(keyCode: Int): Boolean {
            if (keyCode != KeyEvent.KEYCODE_VOICE_ASSIST) return false
            openVoiceCommand()
            return true
        }
    }

    private fun closeQuickMenu(): Boolean {
        if (!quickMenu.isOpen) return false
        quickMenu.close()
        return true
    }

    protected fun openVoiceCommand() {
        val prompt = view?.findViewById<CarDialog>(R.id.voice_command_prompt) ?: return
        val engine = searchEngines.forUrl(browser.navigation.url)
        val playingBefore = fieztaBrowser.media.state?.playing
        Timber.tag(CAR_BROWSER_LOG_TAG).d("voice command opened, media playing before=$playingBefore")
        startVoiceInput(
            voiceCommandOverlay(prompt),
            onResult = { candidates ->
                val command = voiceCommands.command(candidates)
                Timber.tag(CAR_BROWSER_LOG_TAG).d("voice command heard $candidates -> ${command ?: "search"}")
                afterMediaIsBackTo(playingBefore) {
                    if (command != null) runCommand(command) else browser.navigation.load(candidates.first(), search = { engine.searchUrl(it) })
                }
            },
            onInterrupted = { browser.media.resumeIfInterrupted() }
        )
    }

    private fun afterMediaIsBackTo(playingBefore: Boolean?, command: () -> Unit) {
        dropMediaWaiter()
        browser.media.resumeIfInterrupted()
        val media = fieztaBrowser.media
        if (playingBefore == null || media.state?.playing == playingBefore) {
            Timber.tag(CAR_BROWSER_LOG_TAG).d("voice command sent, media playing=${media.state?.playing}")
            command()
            return
        }
        Timber.tag(CAR_BROWSER_LOG_TAG).d("voice command waits for the media to be back to playing=$playingBefore")
        val waiter = BrowserMediaListener { state ->
            if (state.playing != playingBefore) return@BrowserMediaListener
            dropMediaWaiter()
            Timber.tag(CAR_BROWSER_LOG_TAG).d("voice command sent, media back to playing=$playingBefore")
            command()
        }
        mediaWaiter = waiter
        media.addListener(waiter)
    }

    private fun dropMediaWaiter() {
        mediaWaiter?.let { fieztaBrowser.media.removeListener(it) }
        mediaWaiter = null
    }

    private fun voiceCommandOverlay(prompt: CarDialog): VoiceOverlay {
        prompt.onClose = { closeVoiceCommand() }
        return VoiceOverlay(prompt, prompt.findViewById(R.id.voice_command_speech_view), prompt.closeButton)
    }

    override fun onExternalLinkRequested(url: String) =
        confirmPrompt.confirm(getString(R.string.car_external_link_title), getString(R.string.car_prompt_cancel), getString(R.string.car_external_link_open), R.drawable.mozac_ic_open_in) { open ->
            Timber.tag(CAR_BROWSER_LOG_TAG).d("external link: send to phone=$open")
            if (!open) return@confirm
            val posted = PhoneLinkNotification.post(toolbar.context.applicationContext, url)
            showCarToast(toolbar, getString(if (posted) R.string.car_external_link_sent else R.string.car_external_link_notifications_off))
        }

    override val pageSpeechRecognizer = object : PageSpeechRecognizer {
        override fun listen(language: String, onResult: (List<String>) -> Unit, onFailure: (String) -> Unit) {
            val prompt = view?.findViewById<CarDialog>(R.id.voice_command_prompt) ?: return onFailure(PageSpeechErrors.AUDIO_CAPTURE)
            abandonPageSpeech = { onFailure(PageSpeechErrors.NO_SPEECH) }
            val started = startVoiceInput(
                voiceCommandOverlay(prompt),
                onResult = { candidates ->
                    abandonPageSpeech = null
                    browser.media.resumeIfInterrupted()
                    onResult(candidates)
                },
                onInterrupted = {
                    abandonPageSpeech = null
                    browser.media.resumeIfInterrupted()
                    onFailure(PageSpeechErrors.ABORTED)
                }
            )
            if (!started) {
                abandonPageSpeech = null
                onFailure(PageSpeechErrors.NOT_ALLOWED)
            }
        }

        override fun stop() {
            abandonPageSpeech = null
            closeVoiceCommand()
        }
    }

    override fun onMicrophoneRequested(host: String, answer: (MicrophoneChoice?) -> Unit) {
        if (!isRecordAudioGranted()) {
            showCarToast(toolbar, getString(R.string.car_voice_search_no_permission))
            return answer(null)
        }
        val choices = MICROPHONE_CHOICES.map { (_, text, icon) -> CarConfirmPrompt.Choice(getString(text), icon) }
        confirmPrompt.show(getString(R.string.microphone_prompt_title, host), choices, MICROPHONE_CHOICES.lastIndex) { index ->
            answer(index?.let { MICROPHONE_CHOICES[it].first })
        }
    }

    override fun onWebViewRecreated() {
        listenToPlaybackAdvance()
        bindWebView()
        toolbarLayout.reapply()
    }

    private fun keepFullscreenControlsVisible() {
        fullscreenControls.showBriefly()
        toolbarLayout.showBriefly()
    }

    private fun openSearchScreen(engine: SearchEngine, startWithVoice: Boolean) {
        settingsNavigator.open(
            GoToAddressScreen(
                carContext,
                engine = engine,
                engines = searchEngines.engines,
                currentUrl = { browser.navigation.url },
                onTitleChanged = { settingsNavigator.setTitle(it) },
                startWithVoice = startWithVoice,
                keyboard = carScreen.keyboard(),
                startVoiceInput = { overlay, onResult, onInterrupted ->
                    startVoiceInput(overlay, { candidates -> if (!runVoiceCommand(candidates)) onResult(candidates.first()) }, onInterrupted)
                    Unit
                },
                stopVoiceInput = { stopVoiceInput(resumeVideo = false) },
                onClosedWithoutNavigation = { browser.media.resumeIfInterrupted() },
                onAddressConfirmed = { input, search -> browser.navigation.load(input, search); settingsNavigator.closeAll() },
                searchSuggestionsEnabled = { BrowserSettings.isSearchSuggestionsEnabled(carContext) },
                bookmarks = BookmarkUtils::titlesAndUrls
            )
        )
    }

    private fun toggleBookmark(anchor: View, onChanged: () -> Unit) {
        val url = browser.navigation.url
        val status = BookmarkUtils.statusOf(url)
        Timber.tag(CAR_BROWSER_LOG_TAG).d("toggle bookmark: locked=${status == BookmarkStatus.LOCKED} bookmarked=${status != BookmarkStatus.NONE}")
        when (status) {
            BookmarkStatus.LOCKED -> showCarToast(anchor, getString(R.string.car_settings_bookmark_locked))
            BookmarkStatus.SAVED -> {
                BookmarkUtils.removeByUrl(url)
                showCarToast(anchor, getString(R.string.car_settings_bookmark_removed))
                onChanged()
            }
            BookmarkStatus.NONE -> {
                BookmarkUtils.addBookmark(browser, onChanged)
                showCarToast(anchor, getString(R.string.car_settings_bookmark_added))
            }
        }
    }

    private val appLanguageResources
        get() = carContext.applicationContext.resources

    private fun runVoiceCommand(candidates: List<String>): Boolean {
        val command = voiceCommands.match(candidates) ?: return false
        runCommand(command)
        return true
    }

    private fun runCommand(command: VoiceCommand) {
        settingsNavigator.closeAll()
        pendingCommand.hold(command)
        val needsWindowFocus = command == VoiceCommand.FULL_SCREEN
        val hasWindowFocus = view?.hasWindowFocus() == true
        Timber.tag(CAR_BROWSER_LOG_TAG).d("command $command held, needsWindowFocus=$needsWindowFocus hasWindowFocus=$hasWindowFocus")
        pendingCommandView.text = getString(R.string.car_command_applying, getString(labelOf(command)))
        pendingCommandView.visibility = View.VISIBLE
        pendingCommandView.bringToFront()
        if (!needsWindowFocus || hasWindowFocus) {
            pendingCommandView.postDelayed(::runPendingCommand, APPLYING_NOTICE_MILLIS)
        } else {
            showFocusPrompt("command $command waits for focus")
        }
    }

    private fun runPendingCommand() {
        val command = pendingCommand.take() ?: return
        Timber.tag(CAR_BROWSER_LOG_TAG).d("command $command run, hasWindowFocus=${view?.hasWindowFocus()}")
        hidePendingCommand()
        when (command) {
            VoiceCommand.HOME -> browser.navigation.open(BrowserSettings.getHomeUrl(carContext))
            VoiceCommand.BACK -> when {
                browser.page.isVideoFullscreen() -> events.publish(CarEvent.MEDIA_EXIT_FULLSCREEN)
                browser.navigation.canGoBack() -> browser.navigation.goBack()
            }
            VoiceCommand.PLAY -> play()
            VoiceCommand.PAUSE -> pause()
            VoiceCommand.PLAY_PAUSE -> if (isPlaying) pause() else play()
            VoiceCommand.FULL_SCREEN -> {
                toggleFullScreen()
                browser.media.resumeIfInterrupted()
            }
            VoiceCommand.EXIT_FULL_SCREEN -> events.publish(CarEvent.MEDIA_EXIT_FULLSCREEN)
        }
    }

    private fun promptForFocusOnFirstDraw(view: View) {
        val observer = view.viewTreeObserver
        val listener = object : ViewTreeObserver.OnDrawListener {
            private var drawn = false

            override fun onDraw() {
                if (drawn) return
                drawn = true
                view.post {
                    if (observer.isAlive) observer.removeOnDrawListener(this)
                    if (!view.hasWindowFocus()) showFocusPrompt("first draw without window focus")
                }
            }
        }
        observer.addOnDrawListener(listener)
    }

    private fun showFocusPrompt(reason: String) {
        if (focusPrompt.isOpen || view?.hasWindowFocus() == true) return
        Timber.tag(CAR_BROWSER_LOG_TAG).d("focus prompt shown: $reason")
        focusPrompt.show()
        focusPrompt.bringToFront()
    }

    private fun hidePendingCommand() {
        pendingCommandView.visibility = View.GONE
    }

    private fun dropPendingCommand(reason: String) {
        if (!pendingCommand.isHeld) return
        Timber.tag(CAR_BROWSER_LOG_TAG).d("pending command dropped: $reason")
        pendingCommand.clear()
        hidePendingCommand()
    }

    private fun labelOf(command: VoiceCommand): Int = when (command) {
        VoiceCommand.HOME -> R.string.car_quick_menu_home
        VoiceCommand.FULL_SCREEN -> R.string.car_quick_menu_full_screen
        VoiceCommand.EXIT_FULL_SCREEN -> R.string.car_voice_command_exit_full_screen
        VoiceCommand.BACK -> R.string.webview_back
        VoiceCommand.PLAY -> R.string.car_voice_command_play
        VoiceCommand.PAUSE -> R.string.car_voice_command_pause
        VoiceCommand.PLAY_PAUSE -> R.string.car_quick_menu_play_pause
    }

    private fun toggleFullScreen() {
        fullScreenToggleFromPanel = true
        toolbar.removeCallbacks(panelToggleExpiryRunnable)
        toolbar.postDelayed(panelToggleExpiryRunnable, PANEL_TOGGLE_FEEDBACK_TIMEOUT_MILLIS)
        events.publish(CarEvent.MEDIA_TOGGLE_FULLSCREEN)
    }

    private fun pauseForVoiceInput() {
        if (!isPlaying) return
        pause()
        browser.media.markInterrupted()
    }

    private fun startVoiceInput(overlay: VoiceOverlay, onResult: (List<String>) -> Unit, onInterrupted: () -> Unit): Boolean {
        if (!isRecordAudioGranted()) {
            showCarToast(toolbar, getString(R.string.car_voice_search_no_permission))
            return false
        }
        speechInput.start(overlay, onResult, onInterrupted)
        return true
    }

    private fun stopVoiceInput(resumeVideo: Boolean): Unit = speechInput.stop(resumeVideo)

    private fun goBack(): Boolean {
        if (browser.page.isVideoFullscreen()) {
            events.publish(CarEvent.MEDIA_EXIT_FULLSCREEN)
            return true
        }
        if (browser.navigation.canGoBack() && webView.hasFocus()) {
            browser.navigation.goBack()
            return true
        }
        return false
    }

    private fun isOverlayScreenOpen(): Boolean =
        (::settingsNavigator.isInitialized && settingsNavigator.isPanelOpen()) ||
            safetyWarning.isOpen || speechInput.isListening

    private fun onFullscreenVideoTouch(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            swallowingVideoTouch = !fullscreenControls.isInPlace
            fullscreenControls.closeOptions()
            keepFullscreenControlsVisible()
        }
        return swallowingVideoTouch
    }

    private fun isRecordAudioGranted(): Boolean =
        (ContextCompat.checkSelfPermission(carContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            .also { if (!it) Timber.tag(CAR_BROWSER_LOG_TAG).d("RECORD_AUDIO not granted") }

    override fun onResume() {
        super.onResume()
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onResume")
        resumePlayback()
    }

    private fun focusPageForFullscreen(): Boolean {
        return webView.requestFocus() && webView.hasWindowFocus()
    }

    private fun requestAutoFullscreen() {
        val commandId = CommandIds.next()
        Timber.tag(CAR_BROWSER_LOG_TAG).d("[$commandId] auto fullscreen requested: presence=${fieztaBrowser.presence}")
        autoFullscreenCommandId = commandId
        events.publish(CarEvent.MEDIA_ENTER_FULLSCREEN, commandId = commandId)
    }

    private fun fullscreenCommandId(): String =
        autoFullscreenCommandId.takeIf { autoFullscreen.state == AutoFullscreenState.REQUESTED } ?: CommandIds.next()

    private fun fullscreenSource(): String = when {
        autoFullscreen.state == AutoFullscreenState.REQUESTED -> "auto"
        fullScreenToggleFromPanel -> "panel"
        else -> "page or user"
    }

    private fun isAutoFullscreenOnHere(): Boolean =
        SettingsStorage.isAutoFullscreenEnabledForHost(carContext, currentHost())

    private fun currentHost(): String? = HostName.of(browser.navigation.url)

    override fun onStop() {
        super.onStop()
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onStop")
        browser.page.flushCookies()
    }

    private fun resumePlayback() {
        if (webViewBound) {
            browser.media.resumeIfInterrupted()
        }
        handleVoiceVisibility()
    }

    private fun handleVoiceVisibility() {
        val granted = isRecordAudioGranted()
        voiceButton?.isEnabled = granted
        voiceButton?.alpha = if (granted) 1f else DISABLED_ALPHA
        voiceButton?.setImageResource(if (granted) R.drawable.ic_car_voice else R.drawable.ic_car_voice_off)
    }

    override fun onPause() {
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onPause")
        super.onPause()
        dropPendingCommand("paused")
        saveState()
        browser.page.flushCookies()
    }

    override fun onDetach() {
        BrowserTabs.close(BrowserTab.CAR, openSentUrl)
        super.onDetach()
    }

    override fun onDestroy() {
        Timber.tag(CAR_BROWSER_LOG_TAG).d("LIFECYCLE[$instanceId] onDestroy")
        carInfo?.disconnect()
        super.onDestroy()
    }

    override fun onDestroyView() {
        dropMediaWaiter()
        fieztaBrowser.onCarShortcut = {}
        fieztaBrowser.nativeFullscreenByDefault = { false }
        fieztaBrowser.focusPageForFullscreen = { false }
        view?.viewTreeObserver?.removeOnWindowFocusChangeListener(onWindowFocusChanged)
        dropPendingCommand("view destroyed")
        stopVoiceInput(resumeVideo = false)
        voiceButton = null
        keyHandlers.remove(quickMenu)
        keyHandlers.remove(voiceCommandKey)
        if (::carSettingsPanel.isInitialized) {
            carSettingsPanel.release()
        }
        if (::settingsNavigator.isInitialized) {
            settingsNavigator.release()
        }
        if (::realtimeSettingsSync.isInitialized) {
            realtimeSettingsSync.unregister()
        }
        favoritesBar?.release()
        favoritesBar = null
        if (webViewBound) {
            stopListeningToPlaybackAdvance()
            unbindFromBrowser()
        }
        super.onDestroyView()
    }

    override fun onFullScreenUnavailable() {
        Timber.tag(CAR_BROWSER_LOG_TAG).w("[${fullscreenCommandId()}] fullscreen unavailable: source=${fullscreenSource()}")
        fullScreenToggleFromPanel = false
        if (autoFullscreen.state == AutoFullscreenState.REQUESTED) {
            autoFullscreen.onUnavailable()
            return
        }
        if (!isAdded) return
        showCarToast(toolbar, getString(R.string.car_settings_fullscreen_unavailable))
    }

    override fun onVideoElementDiscovered() {
        aspectRatio?.reapply()
    }

    override fun onShowKeyboardFromJS(oldText: String) = pageKeyboard.show(oldText)

    override fun onHideKeyboardFromJS() = pageKeyboard.hide()

    private val fullscreenControlsHost = object : FullscreenControls.Host {
        override val isVideoFullscreen: Boolean get() = browser.page.isVideoFullscreen()
        override val layoutKey: String get() = toolbarLayout.layoutKey
        override fun videoArea(): Box? {
            val videoArea = toolbarLayout.webViewContainer
            if (videoArea.width <= 0 || videoArea.height <= 0) return null
            return boxOf(videoArea)
        }
        override fun obstacles(): List<Box> = (toolbarLayout.obstacles() + settingsScreen).mapNotNull(::boxIfVisible)
        override fun onExit() = events.publish(CarEvent.MEDIA_EXIT_FULLSCREEN)
        override fun onAutoFullscreenChanged(enabled: Boolean) {
            SettingsStorage.setAutoFullscreenEnabled(carContext, currentHost(), enabled)
            autoFullscreen.onSettingChanged()
        }
        override fun onAspectRatioSelected(aspectRatio: AspectRatio) = setAspectRatio(aspectRatio)
        override fun onFullscreenModeChanged(native: Boolean) = SettingsStorage.setNativeFullscreen(carContext, currentHost(), native)
        override fun onCoverPositionChanged(position: Int) {
            SettingsStorage.setCoverPosition(carContext, currentHost(), position)
            aspectRatio?.reapply()
        }
        override fun onInteraction() = toolbarLayout.showBriefly()
        override fun onDragStarted() = toolbarLayout.holdOpen()
        override fun onDragFinished() = toolbarLayout.showBriefly()
    }

    private fun boxIfVisible(view: View): Box? {
        if (view.visibility != View.VISIBLE || view.width <= 0 || view.height <= 0) return null
        return boxOf(view)
    }

    private fun boxOf(view: View) = Box(view.left.toFloat(), view.top.toFloat(), view.width.toFloat(), view.height.toFloat())

    private fun setAspectRatio(ratio: AspectRatio) {
        aspectRatio?.set(ratio)
        fullscreenControls.check(ratio)
    }

    override fun onReadyToExitSafetyInstructions(warningFragment: SafetyWarningFragment?) = safetyWarning.accept()

    override fun onPageLoadingChanged(loading: Boolean) {
        if (loading) {
            autoFullscreen.onPageLoading()
        }
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }

    override fun onUnhandledKeyEvent(event: KeyEvent) {
        if (safetyWarning.isOpen && event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            onReadyToExitSafetyInstructions(null)
            return
        }
        if (!browser.page.isVideoFullscreen()) return
        Timber.tag(CAR_BROWSER_LOG_TAG).d("fullscreen key ${KeyEvent.keyCodeToString(event.keyCode)}")
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                toolbarLayout.show()
                fullscreenControls.show()
                fullscreenControls.focus()
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                fullscreenControls.clearFocus()
                toolbarLayout.hide()
                fullscreenControls.hide(animated = true)
            }
            KeyEvent.KEYCODE_DPAD_CENTER -> if (isPlaying) pause() else play()
            KeyEvent.KEYCODE_DPAD_RIGHT -> browser.media.seekBy(SEEK_STEP_SECONDS)
            KeyEvent.KEYCODE_DPAD_LEFT -> browser.media.seekBy(-SEEK_STEP_SECONDS)
        }
    }

    companion object {
        private val MICROPHONE_CHOICES = listOf(
            Triple(MicrophoneChoice.DENY, R.string.microphone_prompt_deny, R.drawable.ic_car_close),
            Triple(MicrophoneChoice.ALWAYS, R.string.microphone_prompt_allow_always, R.drawable.ic_car_voice),
            Triple(MicrophoneChoice.ONCE, R.string.microphone_prompt_allow_once, R.drawable.ic_car_voice)
        )
        private const val DISABLED_ALPHA = 0.38f
        private const val APPLYING_NOTICE_MILLIS = 600L
        private const val PANEL_TOGGLE_FEEDBACK_TIMEOUT_MILLIS = 3000L
        private const val SEEK_STEP_SECONDS = 10
    }
}
