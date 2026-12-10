package proto.media.fiezta.browser.car

import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.CarEventHandler
import proto.media.fiezta.browser.car.events.carEvents
import proto.media.fiezta.browser.car.events.nativeFullscreenByDefault
import proto.media.fiezta.browser.car.events.onCarShortcut
import proto.media.fiezta.browser.car.gestures.WheelKeyHandler
import proto.media.fiezta.browser.car.phonelink.PhoneLinkNotification
import proto.media.fiezta.browser.car.projection.CarActivityHost
import proto.media.fiezta.browser.car.projection.CarFragment
import proto.media.fiezta.browser.car.projection.DriverSideMirror
import proto.media.fiezta.browser.car.prompts.ui.CarConfirmPrompt
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import proto.media.fiezta.browser.car.safety.ui.SafetyWarningFragment
import timber.log.Timber

import proto.media.fiezta.browser.car.projection.CarInfo
import proto.media.fiezta.browser.car.projection.CarScreen
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.media.fullscreen.PageCallbacks
import proto.media.fiezta.browser.permissions.MicrophoneChoice
import proto.media.fiezta.browser.permissions.MicrophonePrompt
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PlaybackVerdict
import android.media.AudioManager
import proto.media.fiezta.browser.car.projection.CarMicrophone
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.tabs.BrowserTab
import proto.media.fiezta.browser.tabs.BrowserTabs
import proto.media.fiezta.browser.keys.KeyHandlerChain
import proto.media.fiezta.browser.keys.KeyPressHandler
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.support.v4.content.ContextCompat
import android.support.v7.widget.LinearLayoutManager
import android.support.v7.widget.RecyclerView
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.os.SystemClock
import android.view.ViewTreeObserver
import com.github.zagum.speechrecognitionview.RecognitionProgressView
import proto.media.hyflex.microphone.PageSpeechErrors
import proto.media.hyflex.microphone.PageSpeechRecognizer
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.fiezta.browser.car.voice.PendingCommand
import proto.media.fiezta.browser.car.voice.VoiceCommand
import proto.media.fiezta.browser.car.voice.VoiceCommandRule
import proto.media.fiezta.browser.car.voice.VoiceCommands
import proto.media.fiezta.browser.bookmarks.Bookmark
import proto.media.fiezta.browser.bookmarks.BookmarkUtils
import proto.media.fiezta.browser.bookmarks.SiteColorStore
import proto.media.fiezta.support.search.SearchEngine
import proto.media.fiezta.support.search.SearchEngineSelector
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.HyflexChromeClient
import io.realm.OrderedRealmCollectionChangeListener
import io.realm.Realm
import io.realm.RealmResults
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.settings.car.ScreenSide
import proto.media.fiezta.browser.settings.car.ToolbarPosition
import proto.media.fiezta.browser.car.settings.CarRealtimeSettingsSync
import proto.media.fiezta.browser.car.settings.ui.CarSettingsNavigator
import proto.media.fiezta.browser.car.settings.ui.CarSettingsPanel
import proto.media.fiezta.browser.car.settings.ui.CarSettingsPanelLayout
import proto.media.fiezta.browser.car.bookmarks.ui.BookmarksScreen
import proto.media.fiezta.browser.car.bookmarks.ui.CarFavoritesBarAdapter
import proto.media.fiezta.browser.car.address.ui.GoToAddressScreen
import proto.media.fiezta.browser.car.keyboard.ui.CarPageKeyboard
import proto.media.fiezta.browser.car.menu.ui.CarMenuBubble
import proto.media.fiezta.browser.car.menu.ui.CarQuickMenu
import proto.media.fiezta.browser.car.voice.FinalResultRecognitionListener
import proto.media.fiezta.browser.car.voice.ui.VoiceOverlay
import proto.media.fiezta.browser.car.fullscreen.AutoFullscreen
import proto.media.fiezta.browser.car.fullscreen.AutoFullscreenState
import proto.media.fiezta.browser.api.BrowserPresence
import proto.media.fiezta.browser.api.BrowserStateListener
import proto.media.fiezta.browser.api.AspectRatio
import proto.media.fiezta.browser.api.ValueListener
import proto.media.fiezta.browser.api.VoiceState
import proto.media.fiezta.browser.car.fullscreen.FullscreenControlsPlacement.Box
import proto.media.fiezta.browser.car.fullscreen.ui.FullscreenControls
import proto.media.fiezta.browser.car.toolbar.CarToolbarAutoHide

abstract class CarBrowserFragment : CarFragment(), CarActivityHost.Callbacks,
    SafetyWarningFragment.FragmentInteractionListener, CarBrowserUi {

    protected abstract val fieztaBrowser: FieztaBrowser
    protected abstract val appInfo: String

    protected val browser: HyflexBrowser get() = fieztaBrowser.hyflex
    private val searchEngines: SearchEngineSelector get() = fieztaBrowser.searchEngines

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
        log = { Timber.tag(TAG).d(it) },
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


    private var isParkingEngaged = false
    protected lateinit var quickMenu: CarQuickMenu
    private lateinit var pendingCommandView: TextView
    private val pendingCommand = PendingCommand(PENDING_COMMAND_MAX_AGE_MILLIS)
    private val dropStalePendingCommand = Runnable {
        if (pendingCommand.dropIfStale(SystemClock.uptimeMillis())) {
            Timber.tag(TAG).d("pending command dropped: the window got no focus in time")
            hidePendingCommand()
        }
    }
    private val runPendingCommandOnFocus = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
        Timber.tag(TAG).d("car window focus: $hasFocus, pendingCommand=${pendingCommand.isHeld}, autoFullscreen=${autoFullscreen.state}")
        if (hasFocus) runPendingCommand()
    }
    private val voiceCommands by lazy {
        VoiceCommands(
            listOf(
                rule(VoiceCommand.EXIT_FULL_SCREEN, R.array.voice_command_exit_full_screen, R.array.voice_command_exit_full_screen_english),
                rule(VoiceCommand.HOME, R.array.voice_command_home, R.array.voice_command_home_english, anywhere = true),
                rule(VoiceCommand.FULL_SCREEN, R.array.voice_command_full_screen, R.array.voice_command_full_screen_english, anywhere = true),
                rule(VoiceCommand.FULL_SCREEN, R.array.voice_command_enlarge, R.array.voice_command_enlarge_english),
                rule(VoiceCommand.BACK, R.array.voice_command_back, R.array.voice_command_back_english),
                rule(VoiceCommand.PLAY, R.array.voice_command_play, R.array.voice_command_play_english),
                rule(VoiceCommand.PAUSE, R.array.voice_command_pause, R.array.voice_command_pause_english)
            )
        )
    }
    private lateinit var confirmPrompt: CarConfirmPrompt
    private var carInfo: CarInfo? = null
    private val webView: View
        get() = fieztaBrowser.view.pageView!!
    private var webViewBound = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeRecognitionProgressView: RecognitionProgressView? = null
    private var carMicrophone: CarMicrophone? = null
    private var abandonPageSpeech: (() -> Unit)? = null
    private var activeVoiceOverlay: View? = null
    private lateinit var progressBar: ProgressBar
    private lateinit var toolbar: View
    private val toolbarHideRunnable = Runnable { if (canAutoHideNow() || browser.page.isVideoFullscreen()) hideToolbar() }
    private var fullScreenToggleFromPanel = false
    private var swallowingVideoTouch = false
    private val panelToggleExpiryRunnable = Runnable { fullScreenToggleFromPanel = false }
    private var warningAccepted = false
    private lateinit var fullscreenControls: FullscreenControls
    private var autoFullscreenCommandId: String? = null
    private var voiceButton: ImageButton? = null
    private lateinit var settingsPanel: CarSettingsPanelLayout
    private lateinit var settingsScreen: View
    private lateinit var settingsScreenTitle: TextView
    private lateinit var settingsNavigator: CarSettingsNavigator
    private lateinit var carSettingsPanel: CarSettingsPanel
    private lateinit var container: LinearLayout
    private lateinit var toolbarWrapper: View
    private lateinit var webViewContainer: View
    private lateinit var webViewSlot: FrameLayout
    private lateinit var rootLayout: FrameLayout
    private lateinit var menuBubble: CarMenuBubble
    private lateinit var menuBubbleView: ImageView
    private lateinit var realtimeSettingsSync: CarRealtimeSettingsSync
    private lateinit var favoritesBar: RecyclerView
    private lateinit var favoritesBarAdapter: CarFavoritesBarAdapter
    private var favoritesBarBookmarks: RealmResults<Bookmark>? = null
    private var favoritesBarRealm: Realm? = null
    private val siteColorListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        favoritesBarAdapter.notifyDataSetChanged()
    }

    private var toolbarPosition = ToolbarPosition.LEFT
    private var driverSide = ScreenSide.LEFT
    private var mirroredSide = ScreenSide.LEFT
    private var autoHideEnabled = false
    private var bookmarksBarEnabled = false
    private var warningScreenOpen = false
    private lateinit var pageKeyboard: CarPageKeyboard

    private val openSentUrl: (String) -> Unit = { url -> browser.navigation.open(url) }
    private val instanceId = Integer.toHexString(System.identityHashCode(this))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onCreate")
    }

    override fun onAttach(context: Context?) {
        super.onAttach(context)
        context!!.theme.applyStyle(R.style.Theme_Car, true)
        carInfo = CarInfo(context!!, object : CarInfo.Listener {
            override fun onDriverSide(side: ScreenSide) {
                this@CarBrowserFragment.context?.let { CarBrowserSettings.setCarReportedDriverSide(it, side) }
            }

            override fun onParkingBrake(engaged: Boolean) = setParkingBrake(engaged)
        }).also { it.connect() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_webview_car, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onViewCreated")

        val carScreen = CarScreen(context!!)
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
        val backButton = view.findViewById<ImageButton>(R.id.back_button)
        backButton.setOnClickListener { goBack() }
        settingsPanel = view.findViewById(R.id.settings_panel)
        settingsPanel.clipToOutline = true
        settingsScreen = view.findViewById(R.id.settings_screen)
        settingsScreenTitle = view.findViewById(R.id.settings_screen_title)
        val settingsScreenBody = view.findViewById<FrameLayout>(R.id.settings_screen_body)
        settingsNavigator = CarSettingsNavigator(
            settingsPanel, view.findViewById(R.id.settings_panel_outside), settingsScreen, settingsScreenBody,
            settingsScreenTitle, LayoutInflater.from(context), mirroredToDriver = { mirroredSide == ScreenSide.RIGHT },
            onPanelClosedWhenIdle = { scheduleAutoHide() }
        )
        carSettingsPanel = CarSettingsPanel(
            settingsPanel, browser, fieztaBrowser.page.config, { pageHost },
            object : CarSettingsPanel.Callbacks {
                override fun isFullScreen(): Boolean = browser.page.isVideoFullscreen()
                override fun toggleFullScreen() = this@CarBrowserFragment.toggleFullScreen()
                override fun isFavorite(url: String?): Boolean = isBookmarked(url)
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
                    context!!,
                    currentUrl = { browser.navigation.url },
                    onAddCurrentSite = { BookmarkUtils.addBookmark(browser) },
                    onBookmarkSelected = { url -> browser.navigation.open(url); settingsNavigator.closeAll() }
                )
            )
        }
        view.findViewById<View>(R.id.settings_open_go_to_address).setOnClickListener {
            openSearchScreen(searchEngines.fallback, startWithVoice = false)
        }
        val homeButton = view.findViewById<ImageButton>(R.id.home_button)
        homeButton.setOnClickListener { browser.navigation.open(BrowserSettings.getHomeUrl(context!!)) }
        fullscreenControls = FullscreenControls(view.findViewById(R.id.fullscreen_corner_controls), fullscreenControlsHost)
        fieztaBrowser.onCarShortcut = { event -> if (event == CarEvent.SHORTCUT1) quickMenu.open() else openVoiceCommand() }
        fieztaBrowser.nativeFullscreenByDefault = { SettingsStorage.isNativeFullscreenForHost(context!!, currentHost()) }
        quickMenu = CarQuickMenu(view.findViewById(R.id.quick_menu), events) { item -> item.command?.let(::runCommand) }
        keyHandlers.add(wheelGestures)
        keyHandlers.add(quickMenu)
        keyHandlers.add(voiceCommandKey)
        pendingCommandView = view.findViewById(R.id.car_pending_command)
        view.viewTreeObserver.addOnWindowFocusChangeListener(runPendingCommandOnFocus)
        confirmPrompt = CarConfirmPrompt(view.findViewById(R.id.confirm_prompt), events) { webView.requestFocus() }
        val refreshButton = view.findViewById<ImageButton>(R.id.refresh_button)
        refreshButton.setOnClickListener { browser.navigation.reload() }
        val voiceButton = view.findViewById<ImageButton>(R.id.voice_button)
        this.voiceButton = voiceButton
        voiceButton.setOnClickListener { openSearchScreen(searchEngines.forUrl(browser.navigation.url), startWithVoice = true) }

        handleVoiceVisibility()
        toolbar = view.findViewById(R.id.toolbar)
        container = view.findViewById(R.id.container)
        toolbarWrapper = view.findViewById(R.id.toolbar_wrapper)
        webViewContainer = view.findViewById(R.id.webview_container)
        rootLayout = view.findViewById(R.id.root_layout)
        rootLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            fullscreenControls.onLayoutChanged()
        }
        menuBubbleView = view.findViewById(R.id.menu_bubble)
        menuBubble = CarMenuBubble(
            menuBubbleView,
            onTap = { toggleToolbarFromBubble() },
            onMoved = { x, y -> CarBrowserSettings.setCarMenuBubblePosition(context!!, x, y) }
        )
        autoHideEnabled = CarBrowserSettings.isCarToolbarAutoHide(context!!)
        bookmarksBarEnabled = CarBrowserSettings.isCarBookmarksBarVisible(context!!)

        favoritesBar = view.findViewById(R.id.car_favorites_bar)
        favoritesBar.layoutManager = LinearLayoutManager(context)
        favoritesBarAdapter = CarFavoritesBarAdapter(emptyList())
        favoritesBarAdapter.setOnBookmarkSelected { bookmark -> bookmark.url?.let { browser.navigation.open(it) } }
        favoritesBar.adapter = favoritesBarAdapter
        SiteColorStore.registerChangeListener(context!!, siteColorListener)
        val favoritesRealm = Realm.getDefaultInstance()
        favoritesBarRealm = favoritesRealm
        BookmarkUtils.seedDefaultFavoritesOnce(context!!, favoritesRealm)
        val favoritesBookmarks = BookmarkUtils.getBookmarks(favoritesRealm)
        favoritesBarBookmarks = favoritesBookmarks
        favoritesBarAdapter.setBookmarks(favoritesBookmarks.toMutableList())
        favoritesBarAdapter.notifyDataSetChanged()
        favoritesBookmarks.addChangeListener(OrderedRealmCollectionChangeListener<RealmResults<Bookmark>> { results, _ ->
            if (isAdded && context != null) {
                favoritesBarAdapter.setBookmarks(results.toMutableList())
                favoritesBarAdapter.notifyDataSetChanged()
            }
        })
        Handler(Looper.getMainLooper()).post {
            aspectRatio?.value?.value?.let(fullscreenControls::check)
            aspectRatio?.reapply()
        }

        bindWebView()
        carScreen.hideAppHeader()

        driverSide = CarBrowserSettings.getCarDriverSide(context!!)
        mirrorToDriverSide()
        applyToolbarPosition(storedToolbarPosition())
        if (autoHideEnabled) {
            toolbarWrapper.post { hideToolbarImmediate() }
        }

        realtimeSettingsSync = CarRealtimeSettingsSync(
            context!!,
            onPositionChanged = { view.post { refreshToolbarPlacement(view as ViewGroup) } },
            onAutoHideChanged = { enabled ->
                view.post { setAutoHideEnabled(enabled) }
            },
            onBookmarksBarChanged = { visible ->
                view.post { setBookmarksBarEnabled(visible) }
            },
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

        activityHost.addActivityCallback(this)
    }

    private fun storedToolbarPosition(): ToolbarPosition =
        ToolbarPosition.parse(CarBrowserSettings.getCarToolbarPosition(context!!), driverSide)

    private fun refreshToolbarPlacement(root: ViewGroup) {
        val previousPosition = toolbarPosition
        val previousDriverSide = driverSide
        driverSide = CarBrowserSettings.getCarDriverSide(context!!)
        val position = storedToolbarPosition()
        if (position == previousPosition && driverSide == previousDriverSide) return
        CarBrowserSettings.clearCarFullscreenControlsPosition(context!!)
        android.transition.TransitionManager.beginDelayedTransition(
            root,
            android.transition.AutoTransition().excludeTarget(menuBubbleView, true)
        )
        mirrorToDriverSide()
        applyToolbarPosition(position)
        if (position != previousPosition) {
            showCarToast(root, getString(R.string.car_settings_toolbar_position, getHumanText(position)))
        }
    }

    private fun mirrorToDriverSide() {
        if (mirroredSide == driverSide) return
        DriverSideMirror.flip(rootLayout)
        mirroredSide = driverSide
    }

    private fun bindWebView() {
        webView.id = R.id.web_view
        val fullScreenVideoView = view!!.findViewById<ViewGroup>(R.id.full_screen_view)
        val videoEnabledWebChromeClient = fieztaBrowser.view.chromeClient!!
        fieztaBrowser.view.bindVideoChrome(webViewContainer, fullScreenVideoView, ProgressBar(context))
        videoEnabledWebChromeClient.protectedContentAllowed = {
            BrowserSettings.isProtectedContentAllowed(context!!)
        }
        if (resources.getBoolean(R.bool.isNight)) {
            webView.setBackgroundColor(Color.BLACK)
        }
        webView.requestFocus()
        webView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN && canAutoHideNow() && isToolbarShown()) {
                hideToolbar()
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
                        showAndHideToolbarAnimation()
                        fullscreenControls.showBriefly()
                        return@setOnKeyListener true
                    }
                }
                false
            } else {
                event.action == KeyEvent.ACTION_DOWN && !browser.page.isVideoFullscreen() && onDpad(keyCode)
            }
        }

        val carScreen = CarScreen(context!!)
        videoEnabledWebChromeClient.setOnToggledFullscreen(object : HyflexChromeClient.ToggledFullscreenCallback {
            override fun toggledFullscreen(fullscreen: Boolean) {
                Timber.tag(TAG).d("[${fullscreenCommandId()}] fullscreen=$fullscreen: source=${fullscreenSource()}")
                if (fullscreen) {
                    carScreen.hideAppHeader()
                    carScreen.hideConnectivityLevel()
                }
                if (!isAdded) {
                    fullScreenToggleFromPanel = false
                    return
                }
                carSettingsPanel.refresh()
                if (fullscreen) {
                    aspectRatio?.reapply()
                    fullscreenControls.setAutoFullscreenChecked(isAutoFullscreenOnHere())
                    fullscreenControls.setNativeFullscreen(SettingsStorage.isNativeFullscreenForHost(context!!, currentHost()))
                    fullscreenControls.setCoverPosition(SettingsStorage.coverPosition(context!!, currentHost()))
                    if (autoFullscreen.state == AutoFullscreenState.REQUESTED) showCarToast(toolbar, getString(R.string.car_fullscreen_auto_entered))
                }
                autoFullscreen.onDisplay(fullscreen)
                if (fullScreenToggleFromPanel) {
                    fullScreenToggleFromPanel = false
                    showCarToast(
                        toolbar,
                        getString(
                            if (fullscreen) R.string.car_settings_fullscreen_on
                            else R.string.car_settings_fullscreen_off
                        )
                    )
                }
                if (fullscreen) {
                    hideToolbar()
                    fullscreenControls.hide(animated = false)
                    favoritesBar.visibility = View.GONE
                    refreshMenuBubbleVisibility()
                } else {
                    showToolbar()
                    fullscreenControls.hide(animated = false)
                    if (bookmarksBarEnabled) favoritesBar.visibility = View.VISIBLE
                    refreshMenuBubbleVisibility()
                }
            }
        })
        videoEnabledWebChromeClient.setVideoTouchListener { _, event -> onFullscreenVideoTouch(event) }
    }

    protected val isVoiceCommandOpen: Boolean
        get() = activeVoiceOverlay?.id == R.id.voice_command_prompt

    protected fun closeVoiceCommand(): Boolean {
        if (!isVoiceCommandOpen) return false
        stopVoiceInput(resumeVideo = true)
        abandonPageSpeech?.invoke()
        abandonPageSpeech = null
        return true
    }

    protected val keyHandlers = KeyHandlerChain()

    private val events
        get() = fieztaBrowser.carEvents

    private val wheelGestures = WheelKeyHandler({ events }, { fieztaBrowser.lastKeyCommandId })

    private val voiceWheelHandler = CarEventHandler { event, _ ->
        if (event == CarEvent.LEFT && !closeVoiceCommand()) stopVoiceInput(resumeVideo = true)
    }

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
        val started = startVoiceInput(
            voiceCommandOverlay(prompt),
            onResult = { candidates ->
                val command = voiceCommands.command(candidates)
                Timber.tag(TAG).d("voice command heard $candidates -> ${command ?: "search"}")
                if (command != null) runCommand(command) else browser.navigation.load(candidates.first(), search = { engine.searchUrl(it) })
            },
            onInterrupted = { browser.media.resumeIfInterrupted() }
        )
    }

    private fun voiceCommandOverlay(prompt: CarDialog): VoiceOverlay {
        prompt.onClose = { closeVoiceCommand() }
        return VoiceOverlay(prompt, prompt.findViewById(R.id.voice_command_speech_view), prompt.closeButton)
    }

    override fun onExternalLinkRequested(url: String) =
        confirmPrompt.confirm(getString(R.string.car_external_link_title), getString(R.string.car_prompt_cancel), getString(R.string.car_external_link_open), R.drawable.mozac_ic_open_in) { open ->
            Timber.tag(TAG).d("external link: send to phone=$open")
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
        val choices = MICROPHONE_CHOICES.map { (choice, text, icon) -> CarConfirmPrompt.Choice(getString(text), icon) }
        confirmPrompt.show(getString(R.string.microphone_prompt_title, host), choices, MICROPHONE_CHOICES.lastIndex) { index ->
            answer(index?.let { MICROPHONE_CHOICES[it].first })
        }
    }

    override fun onWebViewRecreated() {
        listenToPlaybackAdvance()
        bindWebView()
        applyToolbarPosition(toolbarPosition)
    }

    private fun keepFullscreenControlsVisible() {
        fullscreenControls.showBriefly()
        showAndHideToolbarAnimation()
    }

    private fun openSearchScreen(engine: SearchEngine, startWithVoice: Boolean) {
        settingsNavigator.open(
            GoToAddressScreen(
                context!!,
                engine = engine,
                engines = searchEngines.engines,
                currentUrl = { browser.navigation.url },
                onTitleChanged = { settingsNavigator.setTitle(it) },
                startWithVoice = startWithVoice,
                keyboard = CarScreen(context!!).keyboard(),
                startVoiceInput = { overlay, onResult, onInterrupted ->
                    startVoiceInput(overlay, { candidates -> if (!runVoiceCommand(candidates)) onResult(candidates.first()) }, onInterrupted)
                    Unit
                },
                stopVoiceInput = { stopVoiceInput(resumeVideo = false) },
                onClosedWithoutNavigation = { browser.media.resumeIfInterrupted() },
                onAddressConfirmed = { input, search -> browser.navigation.load(input, search); settingsNavigator.closeAll() },
                searchSuggestionsEnabled = { BrowserSettings.isSearchSuggestionsEnabled(context!!) },
                bookmarks = ::bookmarkTitlesAndUrls
            )
        )
    }

    private fun isBookmarked(url: String?): Boolean {
        val realm = Realm.getDefaultInstance()
        return try {
            BookmarkUtils.findByUrl(realm, url) != null
        } finally {
            realm.close()
        }
    }

    private fun toggleBookmark(anchor: View, onChanged: () -> Unit) {
        val url = browser.navigation.url
        val realm = Realm.getDefaultInstance()
        val existing = BookmarkUtils.findByUrl(realm, url)
        val preventDelete = existing?.isPreventDelete == true
        val isBookmarked = existing != null
        realm.close()
        Timber.tag(TAG).d("toggle bookmark: locked=$preventDelete bookmarked=$isBookmarked")
        when {
            preventDelete -> showCarToast(anchor, getString(R.string.car_settings_bookmark_locked))
            isBookmarked -> {
                BookmarkUtils.removeByUrl(url)
                showCarToast(anchor, getString(R.string.car_settings_bookmark_removed))
                onChanged()
            }
            else -> {
                BookmarkUtils.addBookmark(browser, onChanged)
                showCarToast(anchor, getString(R.string.car_settings_bookmark_added))
            }
        }
    }

    private fun bookmarkTitlesAndUrls(): List<Pair<String?, String?>> {
        val realm = Realm.getDefaultInstance()
        return try {
            BookmarkUtils.getBookmarks(realm).map { it.title to it.url }
        } finally {
            realm.close()
        }
    }

    private fun rule(command: VoiceCommand, localized: Int, english: Int, anywhere: Boolean = false) =
        VoiceCommandRule(command, voicePhrases(localized, english), anywhere)

    private fun voicePhrases(localized: Int, english: Int): List<String> =
        appLanguageResources.getStringArray(localized).toList() + appLanguageResources.getStringArray(english)

    private val appLanguageResources
        get() = context!!.applicationContext.resources

    private fun runVoiceCommand(candidates: List<String>): Boolean {
        val command = voiceCommands.match(candidates) ?: return false
        runCommand(command)
        return true
    }

    private fun runCommand(command: VoiceCommand) {
        settingsNavigator.closeAll()
        pendingCommand.hold(command, SystemClock.uptimeMillis())
        pendingCommandView.text = getString(R.string.car_command_applying, getString(labelOf(command)))
        pendingCommandView.visibility = View.VISIBLE
        pendingCommandView.bringToFront()
        pendingCommandView.removeCallbacks(dropStalePendingCommand)
        pendingCommandView.postDelayed(dropStalePendingCommand, PENDING_COMMAND_MAX_AGE_MILLIS + 1)
        val needsWindowFocus = command == VoiceCommand.FULL_SCREEN
        Timber.tag(TAG).d("command $command held, needsWindowFocus=$needsWindowFocus hasWindowFocus=${view?.hasWindowFocus()}")
        if (!needsWindowFocus || view?.hasWindowFocus() == true) {
            pendingCommandView.postDelayed(::runPendingCommand, APPLYING_NOTICE_MILLIS)
        }
    }

    private fun runPendingCommand() {
        val command = pendingCommand.take(SystemClock.uptimeMillis()) ?: return
        Timber.tag(TAG).d("command $command run, hasWindowFocus=${view?.hasWindowFocus()}")
        hidePendingCommand()
        when (command) {
            VoiceCommand.HOME -> browser.navigation.open(BrowserSettings.getHomeUrl(context!!))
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

    private fun hidePendingCommand() {
        pendingCommandView.removeCallbacks(dropStalePendingCommand)
        pendingCommandView.visibility = View.GONE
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

    private fun refreshMenuBubbleVisibility() {
        if (autoHideEnabled && !browser.page.isVideoFullscreen()) menuBubble.show() else menuBubble.hide()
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
        if (speechRecognizer != null) {
            stopVoiceInput(resumeVideo = false)
        }
        pauseForVoiceInput()
        val ctx = context!!
        val voiceOverlay = overlay.container
        val recognitionProgressView = overlay.progressView
        activeVoiceOverlay = voiceOverlay
        events.take(voiceWheelHandler)
        activeRecognitionProgressView = recognitionProgressView
        val exitVoiceMode = View.OnClickListener {
            stopVoiceInput(resumeVideo = false)
            onInterrupted()
        }
        recognitionProgressView.setOnClickListener(exitVoiceMode)
        overlay.closeButton.setOnClickListener(exitVoiceMode)

        val newRecognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
        val listener = FinalResultRecognitionListener(object : FinalResultRecognitionListener.Callbacks {
            override fun onFinalResult(candidates: List<String>) {
                if (speechRecognizer !== newRecognizer) return
                stopVoiceInput(resumeVideo = false)
                onResult(candidates)
            }

            override fun onError(error: Int) {
                if (speechRecognizer !== newRecognizer) return
                Timber.tag(TAG).d("voice recognition error $error")
                showCarToast(voiceOverlay, getString(voiceErrorMessage(error)))
                stopVoiceInput(resumeVideo = false)
                onInterrupted()
            }

            override fun onSpeechHeard() {
                if (speechRecognizer === newRecognizer && isVoiceCommandOpen) {
                    (voiceOverlay as? CarDialog)?.restartDeadline()
                }
            }
        }, visuals = recognitionProgressView)
        recognitionProgressView.setRecognitionListener(null)
        newRecognizer.setRecognitionListener(listener)
        val colors = intArrayOf(
            ContextCompat.getColor(ctx, R.color.color1),
            ContextCompat.getColor(ctx, R.color.color2),
            ContextCompat.getColor(ctx, R.color.color3),
            ContextCompat.getColor(ctx, R.color.color4),
            ContextCompat.getColor(ctx, R.color.color5)
        )
        recognitionProgressView.setColors(colors)

        speechRecognizer = newRecognizer
        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, appLanguageResources.configuration.locales[0].toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, VOICE_CANDIDATES)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(voiceCommands.phrases))
            }
        }
        carMicrophone = carInfo?.microphone()?.takeIf { it.streamInto(recognizerIntent) }
        Timber.tag(TAG).i("Voice input from the ${if (carMicrophone != null) "car" else "phone"} microphone")
        newRecognizer.startListening(recognizerIntent)
        fieztaBrowser.voice.report(VoiceState.LISTENING)

        voiceOverlay.visibility = View.VISIBLE
        recognitionProgressView.play()
        return true
    }

    private fun voiceErrorMessage(error: Int): Int = when (error) {
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER -> R.string.car_voice_search_network
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.car_voice_search_no_permission
        else -> R.string.car_voice_search_error
    }

    private fun stopVoiceInput(resumeVideo: Boolean) {
        events.release(voiceWheelHandler)
        carMicrophone?.stop()
        carMicrophone = null
        speechRecognizer?.let {
            it.cancel()
            it.destroy()
        }
        if (speechRecognizer != null) fieztaBrowser.voice.report(VoiceState.IDLE)
        speechRecognizer = null
        activeRecognitionProgressView?.let {
            it.stop()
            it.setOnClickListener(null)
        }
        activeRecognitionProgressView = null
        activeVoiceOverlay?.visibility = View.GONE
        activeVoiceOverlay = null
        if (resumeVideo) {
            browser.media.resumeIfInterrupted()
        }
    }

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

    private fun isToolbarVertical(): Boolean = toolbarPosition.isVertical

    private fun toolbarHiddenTranslation(): Float {
        if (isToolbarVertical()) {
            val w = toolbar.measuredWidth
            return (if (toolbarPosition == ToolbarPosition.LEFT) -w else w).toFloat()
        }
        val h = toolbar.measuredHeight
        return (if (toolbarPosition == ToolbarPosition.TOP) -h else h).toFloat()
    }

    private fun isToolbarShown(): Boolean =
        if (isToolbarVertical()) toolbar.translationX == 0f else toolbar.translationY == 0f

    private fun hideToolbar() {
        menuBubble.showMenuClosed()
        toolbar.animate().cancel()
        if (isToolbarShown()) {
            val t = toolbarHiddenTranslation()
            if (isToolbarVertical()) {
                toolbar.animate().setDuration(200).translationX(t)
            } else {
                toolbar.animate().setDuration(200).translationY(t)
            }
        }
    }

    private fun hideToolbarImmediate() {
        menuBubble.showMenuClosed()
        toolbar.animate().cancel()
        toolbar.removeCallbacks(toolbarHideRunnable)
        val t = toolbarHiddenTranslation()
        if (isToolbarVertical()) toolbar.translationX = t else toolbar.translationY = t
    }

    private fun isOverlayScreenOpen(): Boolean =
        (::settingsNavigator.isInitialized && settingsNavigator.isPanelOpen()) ||
            warningScreenOpen || speechRecognizer != null

    private fun canAutoHideNow(): Boolean =
        CarToolbarAutoHide.canHide(autoHideEnabled, isOverlayScreenOpen(), browser.page.isVideoFullscreen())

    private fun scheduleAutoHide() {
        toolbar.removeCallbacks(toolbarHideRunnable)
        if (canAutoHideNow()) {
            toolbar.postDelayed(toolbarHideRunnable, AUTO_HIDE_IDLE_DELAY_MILLIS)
        }
    }

    private fun showToolbar() {
        menuBubble.showMenuOpen()
        toolbar.visibility = View.VISIBLE
        toolbar.removeCallbacks(toolbarHideRunnable)
        toolbar.animate().cancel()
        if (!isToolbarShown()) {
            if (isToolbarVertical()) {
                toolbar.animate().setDuration(200).translationX(0f)
            } else {
                toolbar.animate().setDuration(200).translationY(0f)
            }
        }
        scheduleAutoHide()
    }

    private fun showAndHideToolbarAnimation() {
        toolbar.removeCallbacks(toolbarHideRunnable)
        showToolbar()
        toolbar.postDelayed(toolbarHideRunnable, 3000)
    }

    private fun onFullscreenVideoTouch(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            swallowingVideoTouch = !fullscreenControls.isInPlace
            fullscreenControls.closeOptions()
            keepFullscreenControlsVisible()
        }
        return swallowingVideoTouch
    }

    private fun applyToolbarPosition(position: ToolbarPosition) {
        val wasToolbarShown = isToolbarShown()
        toolbarPosition = position
        val vertical = position.isVertical
        val bar = toolbar as LinearLayout

        container.orientation = if (vertical) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        bar.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

        val thickness = resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val match = LinearLayout.LayoutParams.MATCH_PARENT

        toolbarWrapper.layoutParams = if (vertical) {
            LinearLayout.LayoutParams(thickness, match, 0f)
        } else {
            LinearLayout.LayoutParams(match, thickness, 0f)
        }

        webViewContainer.layoutParams = if (vertical) {
            LinearLayout.LayoutParams(0, match, 1f)
        } else {
            LinearLayout.LayoutParams(match, 0, 1f)
        }

        detachToolbarWrapper()
        container.addView(toolbarWrapper, if (position.barFirst) 0 else container.childCount)

        val order = if (!vertical && driverSide == ScreenSide.RIGHT) TOOLBAR_ORDER.reversedArray() else TOOLBAR_ORDER
        val buttons = order.map { bar.findViewById<View>(it) }
        positionSettingsPanel(thickness)
        bar.layoutParams = FrameLayout.LayoutParams(match, match)
        bar.removeAllViews()
        for (b in buttons) {
            b.layoutParams = if (vertical) {
                LinearLayout.LayoutParams(thickness, 0, 1f)
            } else {
                LinearLayout.LayoutParams(thickness, thickness, 0f).apply {
                    val halfSpacing = resources.getDimensionPixelSize(R.dimen.car_toolbar_button_spacing) / 2
                    setMargins(halfSpacing, 0, halfSpacing, 0)
                }
            }
            bar.addView(b)
        }

        assignToolbarFocus(order, position)

        cancelToolbarHideAnimation()

        placeFullscreenControls(thickness)

        applyAutoHideOverlay(wasToolbarShown)
        positionFavoritesBar(position)
    }

    private fun favoritesBarOnLeft(position: ToolbarPosition): Boolean =
        position.favoritesBarSide(driverSide) == ScreenSide.LEFT

    private fun favoritesBarWidth(): Int =
        if (bookmarksBarEnabled) resources.getDimensionPixelSize(R.dimen.car_favorites_bar_width) else 0

    private fun positionFavoritesBar(position: ToolbarPosition) {
        if (!::favoritesBar.isInitialized) return
        val onLeft = favoritesBarOnLeft(position)
        val width = favoritesBarWidth()
        favoritesBar.visibility = if (bookmarksBarEnabled && !browser.page.isVideoFullscreen()) View.VISIBLE else View.GONE
        favoritesBar.layoutParams = (favoritesBar.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = if (onLeft) Gravity.START else Gravity.END
        }
        webViewSlot.layoutParams = (webViewSlot.layoutParams as FrameLayout.LayoutParams).apply {
            leftMargin = if (onLeft) width else 0
            rightMargin = if (onLeft) 0 else width
        }
    }

    private fun setBookmarksBarEnabled(enabled: Boolean) {
        if (bookmarksBarEnabled == enabled) return
        bookmarksBarEnabled = enabled
        applyToolbarPosition(toolbarPosition)
    }

    private fun setAutoHideEnabled(enabled: Boolean) {
        if (autoHideEnabled == enabled) return
        autoHideEnabled = enabled
        applyToolbarPosition(toolbarPosition)
        if (enabled) {
            toolbarWrapper.post { hideToolbarImmediate() }
        } else {
            showToolbar()
        }
    }

    private fun detachToolbarWrapper() {
        (toolbarWrapper.parent as? ViewGroup)?.removeView(toolbarWrapper)
    }

    private fun toolbarGravity(): Int = when (toolbarPosition) {
        ToolbarPosition.LEFT -> Gravity.START or Gravity.CENTER_VERTICAL
        ToolbarPosition.RIGHT -> Gravity.END or Gravity.CENTER_VERTICAL
        ToolbarPosition.TOP -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ToolbarPosition.BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    }

    private fun applyAutoHideOverlay(wasToolbarShown: Boolean) {
        if (!autoHideEnabled) {
            menuBubble.hide()
            return
        }
        detachToolbarWrapper()
        rootLayout.addView(toolbarWrapper, rootLayout.indexOfChild(menuBubbleView) + 1)

        val vertical = toolbarPosition.isVertical
        val thickness = resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val match = FrameLayout.LayoutParams.MATCH_PARENT
        toolbarWrapper.layoutParams = FrameLayout.LayoutParams(
            if (vertical) thickness else match,
            if (vertical) match else thickness
        ).apply { gravity = toolbarGravity() }

        webViewContainer.layoutParams =
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)

        positionMenuBubble()
        refreshMenuBubbleVisibility()
        if (!wasToolbarShown) {
            toolbarWrapper.post { hideToolbarImmediate() }
        }
    }

    private fun toggleToolbarFromBubble() {
        if (isToolbarShown()) hideToolbar() else showToolbar()
    }

    private fun positionMenuBubble() {
        val margin = resources.getDimensionPixelSize(R.dimen.car_menu_bubble_margin)
        val clearOfToolbar = margin + resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val leftExtra = if (favoritesBarOnLeft(toolbarPosition)) favoritesBarWidth() else 0
        val rightExtra = if (favoritesBarOnLeft(toolbarPosition)) 0 else favoritesBarWidth()
        menuBubbleView.layoutParams = (menuBubbleView.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = toolbarGravity()
            setMargins(
                (if (toolbarPosition == ToolbarPosition.LEFT) clearOfToolbar else margin) + leftExtra,
                if (toolbarPosition == ToolbarPosition.TOP) clearOfToolbar else margin,
                (if (toolbarPosition == ToolbarPosition.RIGHT) clearOfToolbar else margin) + rightExtra,
                if (toolbarPosition == ToolbarPosition.BOTTOM) clearOfToolbar else margin
            )
        }
        menuBubbleView.translationX = 0f
        menuBubbleView.translationY = 0f
        val appContext = context!!.applicationContext
        CarBrowserSettings.getCarMenuBubblePosition(appContext)?.let { (x, y) ->
            menuBubble.placeAt(x, y) { CarBrowserSettings.clearCarMenuBubblePosition(appContext) }
        }
    }

    private val toolbarFocusChangeListener = View.OnFocusChangeListener { focusedView, hasFocus ->
        if (hasFocus) {
            showToolbar()
        } else {
            focusedView.post { if (!toolbar.hasFocus()) scheduleAutoHide() }
        }
    }

    private fun assignToolbarFocus(order: IntArray, position: ToolbarPosition) {
        val vertical = position.isVertical
        for (i in order.indices) {
            val b = toolbar.findViewById<View>(order[i])
            b.onFocusChangeListener = toolbarFocusChangeListener
            b.nextFocusUpId = View.NO_ID
            b.nextFocusDownId = View.NO_ID
            b.nextFocusLeftId = View.NO_ID
            b.nextFocusRightId = View.NO_ID

            val prev = order[if (i == 0) 0 else i - 1]
            val next = order[if (i == order.size - 1) i else i + 1]
            if (vertical) {
                b.nextFocusUpId = prev
                b.nextFocusDownId = next
                if (position == ToolbarPosition.LEFT) {
                    b.nextFocusRightId = R.id.web_view
                } else {
                    b.nextFocusLeftId = R.id.web_view
                }
            } else {
                b.nextFocusLeftId = prev
                b.nextFocusRightId = next
                if (position == ToolbarPosition.TOP) {
                    b.nextFocusDownId = R.id.web_view
                } else {
                    b.nextFocusUpId = R.id.web_view
                }
            }
        }

        webView.nextFocusUpId = View.NO_ID
        webView.nextFocusDownId = View.NO_ID
        webView.nextFocusLeftId = View.NO_ID
        webView.nextFocusRightId = View.NO_ID

        val firstButton = order[0]
        if (vertical) {
            if (position == ToolbarPosition.LEFT) {
                webView.nextFocusLeftId = firstButton
            } else {
                webView.nextFocusRightId = firstButton
            }
        } else {
            if (position == ToolbarPosition.TOP) {
                webView.nextFocusUpId = firstButton
            } else {
                webView.nextFocusDownId = firstButton
            }
        }
    }

    private fun cancelToolbarHideAnimation() {
        menuBubble.showMenuOpen()
        toolbar.removeCallbacks(toolbarHideRunnable)
        toolbar.animate().cancel()
        toolbar.translationX = 0f
        toolbar.translationY = 0f
        toolbar.visibility = View.VISIBLE
    }

    private fun isRecordAudioGranted(): Boolean =
        (ContextCompat.checkSelfPermission(context!!, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            .also { if (!it) Timber.tag(TAG).d("RECORD_AUDIO not granted") }

    override fun onResume() {
        super.onResume()
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onResume")
        resumePlayback()
    }

    private fun requestAutoFullscreen() {
        val commandId = CommandIds.next()
        Timber.tag(TAG).d("[$commandId] auto fullscreen requested: presence=${fieztaBrowser.presence}")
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
        SettingsStorage.isAutoFullscreenEnabledForHost(context!!, currentHost())

    private fun currentHost(): String? = HostName.of(browser.navigation.url)

    override fun onStop() {
        super.onStop()
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onStop")
        browser.page.flushCookies()
    }

    fun resumePlayback() {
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
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onPause")
        super.onPause()
        saveState()
        browser.page.flushCookies()
    }

    override fun onDetach() {
        BrowserTabs.close(BrowserTab.CAR, openSentUrl)
        super.onDetach()
    }

    override fun onDestroy() {
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onDestroy")
        carInfo?.disconnect()

        super.onDestroy()
    }

    override fun onDestroyView() {
        fieztaBrowser.onCarShortcut = {}
        fieztaBrowser.nativeFullscreenByDefault = { false }
        view?.viewTreeObserver?.removeOnWindowFocusChangeListener(runPendingCommandOnFocus)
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
        context?.let { SiteColorStore.unregisterChangeListener(it, siteColorListener) }
        favoritesBarBookmarks?.let {
            it.removeAllChangeListeners()
            favoritesBarBookmarks = null
        }
        favoritesBarRealm?.let {
            it.close()
            favoritesBarRealm = null
        }
        if (webViewBound) {
            stopListeningToPlaybackAdvance()
            unbindFromBrowser()
        }
        super.onDestroyView()
        (context as CarActivityHost).removeActivityCallback(this)
    }

    override fun onConfigChanged() {
        Timber.tag(TAG).d("LIFECYCLE[$instanceId] onConfigChanged")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus) {
            onHideKeyboardFromJS()
        }
    }

    override fun onFullScreenUnavailable() {
        Timber.tag(TAG).w("[${fullscreenCommandId()}] fullscreen unavailable: source=${fullscreenSource()}")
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

    fun setParkingBrake(parkingBrake: Boolean) {
        isParkingEngaged = parkingBrake
        Timber.tag(TAG).d("parking brake engaged=$parkingBrake warningAccepted=$warningAccepted")
        if (!isParkingEngaged && !warningAccepted && CarBrowserSettings.isSafetyWarningEnabled(context!!)) {
            showWarningScreen()
        } else {
            hideWarningScreen()
        }
    }

    private fun hideWarningScreen() {
        if (warningScreenOpen) {
            if (isAdded) {
                webView.visibility = View.VISIBLE
                showToolbar()
                val childFragmentManager = childFragmentManager
                val oldFragment = childFragmentManager.findFragmentByTag(SAFETY_WARNING_FRAGMENT_TAG)
                if (oldFragment != null) {
                    warningScreenOpen = false
                    val fragmentTransaction = childFragmentManager.beginTransaction()
                    fragmentTransaction.remove(oldFragment)
                    fragmentTransaction.setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
                    fragmentTransaction.commitAllowingStateLoss()
                }
            }
            webView.requestFocus()
        }
    }

    private fun showWarningScreen() {
        if (isAdded) {
            warningScreenOpen = true
            val childFragmentManager = childFragmentManager
            var warningFragment =
                childFragmentManager.findFragmentByTag(SAFETY_WARNING_FRAGMENT_TAG) as SafetyWarningFragment?
            if (warningFragment == null) {
                warningFragment = SafetyWarningFragment.newInstance(appInfo)
            }
            val fragmentTransaction = childFragmentManager.beginTransaction()
            fragmentTransaction.replace(R.id.overlay_container, warningFragment, SAFETY_WARNING_FRAGMENT_TAG)
            fragmentTransaction.setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
            fragmentTransaction.commitNow()
            webView.visibility = View.GONE
            toolbar.visibility = View.GONE
        }
    }

    private fun positionSettingsPanel(toolbarThickness: Int) {
        if (!::settingsPanel.isInitialized) return
        val params = settingsPanel.layoutParams as FrameLayout.LayoutParams
        val margin = resources.getDimensionPixelSize(R.dimen.car_settings_panel_margin)
        params.setMargins(margin, margin, margin, margin)
        val reservedByToolbar = if (autoHideEnabled) 0 else toolbarThickness
        params.gravity = if (toolbarPosition.settingsPanelSide(driverSide) == ScreenSide.LEFT) Gravity.START else Gravity.END
        when (toolbarPosition) {
            ToolbarPosition.LEFT -> params.leftMargin += reservedByToolbar
            ToolbarPosition.RIGHT -> params.rightMargin += reservedByToolbar
            ToolbarPosition.TOP -> params.topMargin += reservedByToolbar
            ToolbarPosition.BOTTOM -> params.bottomMargin += reservedByToolbar
        }
        if (favoritesBarOnLeft(toolbarPosition)) {
            params.leftMargin += favoritesBarWidth()
        } else {
            params.rightMargin += favoritesBarWidth()
        }
        settingsPanel.layoutParams = params
    }

    private fun placeFullscreenControls(toolbarThickness: Int) {
        val reserved = if (autoHideEnabled) 0 else toolbarThickness
        fullscreenControls.place(
            defaultOnLeft = toolbarPosition.settingsPanelSide(driverSide) == ScreenSide.LEFT,
            reservedLeft = if (toolbarPosition == ToolbarPosition.LEFT) reserved else 0,
            reservedTop = if (toolbarPosition == ToolbarPosition.TOP) reserved else 0,
            reservedRight = if (toolbarPosition == ToolbarPosition.RIGHT) reserved else 0
        )
    }

    private val fullscreenControlsHost = object : FullscreenControls.Host {
        override val isVideoFullscreen: Boolean get() = browser.page.isVideoFullscreen()
        override val layoutKey: String get() = "${driverSide.name}:${toolbarPosition.name}"
        override fun videoArea(): Box? {
            if (webViewContainer.width <= 0 || webViewContainer.height <= 0) return null
            return boxOf(webViewContainer)
        }
        override fun obstacles(): List<Box> =
            listOfNotNull(boxIfVisible(toolbarWrapper), boxIfVisible(menuBubbleView), boxIfVisible(settingsPanel), boxIfVisible(settingsScreen))
        override fun onExit() = events.publish(CarEvent.MEDIA_EXIT_FULLSCREEN)
        override fun onAutoFullscreenChanged(enabled: Boolean) {
            SettingsStorage.setAutoFullscreenEnabled(context!!, currentHost(), enabled)
            autoFullscreen.onSettingChanged()
        }
        override fun onAspectRatioSelected(aspectRatio: AspectRatio) = setAspectRatio(aspectRatio)
        override fun onFullscreenModeChanged(native: Boolean) = SettingsStorage.setNativeFullscreen(context!!, currentHost(), native)
        override fun onCoverPositionChanged(position: Int) {
            SettingsStorage.setCoverPosition(context!!, currentHost(), position)
            aspectRatio?.reapply()
        }
        override fun onInteraction() = showAndHideToolbarAnimation()
        override fun onDragStarted() {
            toolbar.removeCallbacks(toolbarHideRunnable)
        }
        override fun onDragFinished() = showAndHideToolbarAnimation()
    }

    private fun boxIfVisible(view: View): Box? {
        if (view.visibility != View.VISIBLE || view.width <= 0 || view.height <= 0) return null
        return boxOf(view)
    }

    private fun boxOf(view: View) = Box(view.left.toFloat(), view.top.toFloat(), view.width.toFloat(), view.height.toFloat())

    fun setAspectRatio(ratio: AspectRatio) {
        aspectRatio?.set(ratio)
        fullscreenControls.check(ratio)
    }

    override fun onReadyToExitSafetyInstructions(warningFragment: SafetyWarningFragment?) {
        warningAccepted = true
        hideWarningScreen()
    }

    private fun getHumanText(position: ToolbarPosition): String = when (position) {
        ToolbarPosition.TOP -> getString(R.string.car_toolbar_position_top)
        ToolbarPosition.LEFT -> getString(R.string.car_toolbar_position_left)
        ToolbarPosition.RIGHT -> getString(R.string.car_toolbar_position_right)
        ToolbarPosition.BOTTOM -> getString(R.string.car_toolbar_position_bottom)
    }

    override fun onPageLoadingChanged(loading: Boolean) {
        if (loading) {
            autoFullscreen.onPageLoading()
        }
        progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }

    override fun onUnhandledKeyEvent(event: KeyEvent) {
        if (warningScreenOpen && event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            onReadyToExitSafetyInstructions(null)
            return
        }
        if (!browser.page.isVideoFullscreen()) return
        Timber.tag(TAG).d("fullscreen key ${KeyEvent.keyCodeToString(event.keyCode)}")
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                showToolbar()
                fullscreenControls.show()
                fullscreenControls.focus()
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                fullscreenControls.clearFocus()
                hideToolbar()
                fullscreenControls.hide(animated = true)
            }
            KeyEvent.KEYCODE_DPAD_CENTER -> if (isPlaying) pause() else play()
            KeyEvent.KEYCODE_DPAD_RIGHT -> browser.media.seekBy(10)
            KeyEvent.KEYCODE_DPAD_LEFT -> browser.media.seekBy(-10)
        }
    }

    companion object {
        private val MICROPHONE_CHOICES = listOf(
            Triple(MicrophoneChoice.DENY, R.string.microphone_prompt_deny, R.drawable.ic_car_close),
            Triple(MicrophoneChoice.ALWAYS, R.string.microphone_prompt_allow_always, R.drawable.ic_car_voice),
            Triple(MicrophoneChoice.ONCE, R.string.microphone_prompt_allow_once, R.drawable.ic_car_voice)
        )
        const val SAFETY_WARNING_FRAGMENT_TAG = "safety"
        private const val TAG = "WebViewCarFragment"
        private const val DISABLED_ALPHA = 0.38f
        private const val VOICE_CANDIDATES = 5
        private const val PENDING_COMMAND_MAX_AGE_MILLIS = 3_000L
        private const val APPLYING_NOTICE_MILLIS = 600L
        private const val AUTO_HIDE_IDLE_DELAY_MILLIS = 5000L
        private const val PANEL_TOGGLE_FEEDBACK_TIMEOUT_MILLIS = 3000L

        private val TOOLBAR_ORDER = intArrayOf(
            R.id.home_button,
            R.id.refresh_button,
            R.id.back_button,
            R.id.voice_button,
            R.id.settings_button
        )
    }
}
