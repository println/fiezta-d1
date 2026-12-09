package proto.media.fiezta.browser.phone

import proto.media.fiezta.browser.phone.address.ui.UrlEditText
import timber.log.Timber

import proto.media.fiezta.browser.tabs.BrowserTab
import proto.media.fiezta.browser.tabs.BrowserTabs
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.bookmarks.Bookmark
import proto.media.fiezta.browser.bookmarks.BookmarksClickCallback
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.navigation.HostName
import java.util.concurrent.atomic.AtomicInteger
import proto.media.fiezta.browser.search.AutocompleteUtils
import proto.media.fiezta.browser.search.SearchSuggestClient
import proto.media.hyflex.api.LoadingState
import proto.media.fiezta.browser.permissions.SitePermission
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.UrlChangeKind
import proto.media.fiezta.browser.phone.bookmarks.ui.BookmarksFragment
import proto.media.fiezta.browser.phone.history.ui.HistoryFragment
import proto.media.fiezta.browser.phone.menu.ui.BrowserMenuPopup
import proto.media.fiezta.browser.phone.menu.PhoneBrowserMenu
import proto.media.fiezta.browser.phone.siteinfo.ui.SiteInfoPopup
import proto.media.fiezta.browser.phone.permissions.ui.PhoneMicrophonePrompt

open class PhoneBrowserFragment : Fragment(), BookmarksClickCallback, HistoryFragment.Callback {

    private val TAG = "PhoneBrowserFragment"
    protected lateinit var fieztaBrowser: FieztaBrowser
    protected lateinit var browser: HyflexBrowser
        private set
    private val webView: View
        get() = fieztaBrowser.pageView!!
    private lateinit var editText: UrlEditText
    private lateinit var progressBar: ProgressBar
    private lateinit var eraseButton: ImageButton
    private lateinit var shieldView: ImageView
    private lateinit var microphoneView: ImageView
    private lateinit var clearButton: ImageButton
    private lateinit var castButton: ImageButton
    private lateinit var overflowButton: ImageButton
    private lateinit var rootLayout: View
    private lateinit var editOverlay: View

    private var barHasPage = false

    private var pageIconsShown = false

    private val siteSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> updateMicrophoneIcon() }

    private var currentFavicon: Bitmap? = null

    private val blockedCount = AtomicInteger()

    private var pageHadError = false

    private lateinit var searchSuggestClient: SearchSuggestClient
    private lateinit var suggestionsContainer: View

    private lateinit var suggestionRows: Array<View>
    private lateinit var suggestionTextViews: Array<TextView>
    private lateinit var suggestionFillButtons: Array<View>

    private val sharedPrefs: SharedPreferences by lazy {
        requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    protected open val menu: PhoneBrowserMenu? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        context.theme.applyStyle(R.style.Theme_Browser, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        retainInstance = true
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_webview_phone, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rootLayout = view.findViewById(R.id.root_layout)
        progressBar = view.findViewById(R.id.progress_bar)
        editText = view.findViewById(R.id.edittext_url)
        eraseButton = view.findViewById(R.id.btn_erase)
        shieldView = view.findViewById(R.id.img_shield)
        microphoneView = view.findViewById(R.id.img_microphone)
        clearButton = view.findViewById(R.id.btn_clear)
        castButton = view.findViewById(R.id.btn_send_to_car)
        overflowButton = view.findViewById(R.id.btn_overflow)
        editOverlay = view.findViewById(R.id.edit_overlay)
        suggestionsContainer = view.findViewById(R.id.suggestions_container)
        suggestionRows = arrayOf(
            view.findViewById(R.id.suggestion_row_0),
            view.findViewById(R.id.suggestion_row_1),
            view.findViewById(R.id.suggestion_row_2),
            view.findViewById(R.id.suggestion_row_3),
        )
        suggestionTextViews = Array(suggestionRows.size) { i -> suggestionRows[i].findViewById(R.id.suggestion_text) }
        suggestionFillButtons = Array(suggestionRows.size) { i -> suggestionRows[i].findViewById(R.id.suggestion_fill) }
        searchSuggestClient = SearchSuggestClient("search-suggest", PHONE_SUGGEST_DEBOUNCE_MILLIS, PHONE_SUGGEST_MAX_RESULTS)
        setupBarResources()
        val webViewContainer: ViewGroup = view.findViewById(R.id.container)
        val fullScreenView: ViewGroup = view.findViewById(R.id.full_screen_view)
        fieztaBrowser = FieztaBrowser.createPhone(requireActivity())
        fieztaBrowser.policy.microphonePrompt = PhoneMicrophonePrompt(requireActivity())
        browser = fieztaBrowser.hyflex.apply { allowUniversalFileAccess = true }
        SettingsStorage.registerChangeListener(requireActivity(), siteSettingsListener)
        browser.navigation.addListener(browserListener)
        browser.page.addListener(browserListener)
        fieztaBrowser.showIn(view.findViewById(R.id.web_view_slot))
        webView.id = R.id.web_view
        val videoEnabledWebChromeClient = fieztaBrowser.chromeClient!!
        fieztaBrowser.bindVideoChrome(webViewContainer, fullScreenView, ProgressBar(activity))
        videoEnabledWebChromeClient.protectedContentAllowed = { BrowserSettings.isProtectedContentAllowed(requireContext()) }
        showHome()
        webView.setOnKeyListener { v, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    if (browser.navigation.canGoBack()) {
                        browser.navigation.goBack()
                        return@setOnKeyListener true
                    } else if (webView.visibility == View.VISIBLE) {
                        showHome()
                        return@setOnKeyListener true
                    }
                }
            }
            false
        }
        editText.addTextChangedListener(object : android.text.TextWatcher {
            private var lengthBeforeChange = 0
            private var autocompleting = false

            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                lengthBeforeChange = s.length
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: android.text.Editable) {
                if (autocompleting) {
                    autocompleting = false
                    return
                }
                if (!editText.hasFocus()) {
                    return
                }
                val growing = s.length > lengthBeforeChange
                val cursorAtEnd = editText.selectionStart == s.length && editText.selectionEnd == s.length
                if (growing && cursorAtEnd) {
                    val typed = s.toString()
                    val match = AutocompleteUtils.findMatch(requireActivity(), typed.lowercase())
                    if (match != null && match.length > typed.length) {
                        autocompleting = true
                        s.append(match.substring(typed.length))
                        editText.setSelection(typed.length, s.length)
                    }
                }
                fetchSuggestions(s.toString().substring(0, editText.selectionStart))
                updateClearButtonVisibility()
            }
        })
        editText.setBackListener {
            hideKeyboard(editText)
            editText.clearFocus()
            webView.requestFocus()
            true
        }
        editText.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
            setEditModeActive(hasFocus)
            if (hasFocus) {
                editText.post { editText.selectAll() }
                updateClearButtonVisibility()
            } else {
                clearButton.visibility = View.GONE
                if (browser.navigation.url != null && "about:blank" != browser.navigation.url) {
                    editText.setText(browser.navigation.url)
                }
            }
        }
        clearButton.setOnClickListener {
            editText.setText("")
            editText.requestFocus()
        }
        listOf(shieldView, microphoneView).forEach { it.setOnClickListener { showSiteInfo() } }
        castButton.setOnClickListener {
            val url = browser.navigation.url
            if (url != null) {
                if (BrowserTabs.isOpen(BrowserTab.CAR)) showSendToCarDialog(url) else showCarInactiveDialog()
            }
        }
        overflowButton.setOnClickListener {
            hideKeyboard(editText)
            editText.clearFocus()
            val hasPage = webView.visibility == View.VISIBLE
            BrowserMenuPopup.show(requireActivity(), overflowButton, browser, hasPage, menu, ::showBookmarksScreen, ::showHistoryScreen)
        }
        editOverlay.setOnClickListener {
            hideKeyboard(editText)
            editText.clearFocus()
            webView.requestFocus()
        }
        eraseButton.setOnClickListener {
            Timber.tag(TAG).d("erase browsing")
            browser.navigation.stop()
            browser.navigation.open("about:blank")
            browser.navigation.clearHistory()
            browser.page.clearFormData()
            sharedPrefs.edit().remove(HOME_URL).apply()
            showHome()
            Toast.makeText(activity, R.string.browser_erase_done, Toast.LENGTH_SHORT).show()
        }
        editText.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                onDone(editText)
                hideKeyboard(editText)
                editText.clearFocus()
                webView.visibility = View.VISIBLE
                webView.requestFocus()
                true
            } else {
                false
            }
        }
    }

    private fun showSendToCarDialog(url: String) {
        val builder = AlertDialog.Builder(requireActivity(), R.style.DialogStyle)
        val content = LayoutInflater.from(activity).inflate(R.layout.dialog_send_to_car, null)
        content.findViewById<TextView>(R.id.send_to_car_url).text = url
        builder.setView(content)
        builder.setCancelable(true)
        val dialog = builder.create()

        content.findViewById<View>(R.id.send_to_car_cancel).setOnClickListener {
            dialog.dismiss()
        }
        content.findViewById<View>(R.id.send_to_car_send).setOnClickListener {
            dialog.dismiss()
            Timber.tag(TAG).d("send page to the car")
            BrowserTabs.send(url, BrowserTab.CAR)
            Toast.makeText(activity, R.string.browser_send_to_car_done, Toast.LENGTH_SHORT).show()
        }
        dialog.show()
    }

    private fun showCarInactiveDialog() {
        val builder = AlertDialog.Builder(requireActivity(), R.style.DialogStyle)
        val content = LayoutInflater.from(activity).inflate(R.layout.dialog_car_inactive, null)
        builder.setView(content)
        builder.setCancelable(true)
        val dialog = builder.create()

        content.findViewById<View>(R.id.car_inactive_dismiss).setOnClickListener {
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun showHome() {
        editText.setText("")
        webView.visibility = View.GONE
        updateBarState(false)
        editText.requestFocus()
        val root = view
        if (root != null && !root.hasWindowFocus()) {
            lateinit var listener: ViewTreeObserver.OnWindowFocusChangeListener
            listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (!hasFocus || !isAdded) {
                    return@OnWindowFocusChangeListener
                }
                root.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
                openUrlKeyboard()
            }
            root.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        } else {
            editText.postDelayed({
                if (isAdded) {
                    openUrlKeyboard()
                }
            }, 150)
        }
    }

    private fun showSiteInfo() {
        SiteInfoPopup.show(requireActivity(), browser.navigation.url, currentFavicon, blockedCount.get(), browser.scripts) {
            updateShieldIcon()
        }
    }

    private fun showPageIcons(shown: Boolean) {
        pageIconsShown = shown
        updateMicrophoneIcon()
    }

    private fun updateMicrophoneIcon() {
        val denied = SettingsStorage.microphonePermission(requireActivity(), HostName.of(browser.navigation.url)) == SitePermission.DENIED
        microphoneView.visibility = if (pageIconsShown && denied) View.VISIBLE else View.GONE
    }

    private fun updateShieldIcon() = updateShieldIcon(browser.navigation.url, false)

    private fun updateShieldIcon(url: String?, isError: Boolean = false) {
        val iconRes = if (url == null || !url.startsWith("https://")) {
            R.drawable.mozac_ic_shield_disabled
        } else if (isError) {
            R.drawable.mozac_ic_shield_exclamation_mark_24
        } else {
            val host = HostName.of(url)
            if (SettingsStorage.isAdBlockEnabledForHost(requireActivity(), host))
                R.drawable.mozac_ic_shield_checkmark_24
            else
                R.drawable.mozac_ic_shield_cross_24
        }
        shieldView.setImageDrawable(AppCompatResources.getDrawable(requireActivity(), iconRes))
    }

    private fun openUrlKeyboard() {
        editText.requestFocus()
        val imm = requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager?
        if (imm != null) {
            imm.restartInput(editText)
            imm.showSoftInput(editText, InputMethodManager.SHOW_FORCED)
        }
    }

    private fun setupBarResources() {
        val context = requireActivity()

        editText.typeface = ResourcesCompat.getFont(context, R.font.inter_regular)

        val iconTint = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primaryText))
        ImageViewCompat.setImageTintList(eraseButton, iconTint)
        ImageViewCompat.setImageTintList(shieldView, iconTint)
        ImageViewCompat.setImageTintList(microphoneView, iconTint)
        ImageViewCompat.setImageTintList(clearButton, iconTint)
        ImageViewCompat.setImageTintList(castButton, iconTint)
        ImageViewCompat.setImageTintList(overflowButton, iconTint)
    }

    private fun updateBarState(hasPage: Boolean) {
        barHasPage = hasPage
        val visibility = if (hasPage) View.VISIBLE else View.GONE
        eraseButton.visibility = visibility
        shieldView.visibility = visibility
        castButton.visibility = visibility
        view?.findViewById<View>(R.id.home_view)?.visibility = if (hasPage) View.INVISIBLE else View.VISIBLE
        showPageIcons(hasPage)
    }

    private fun setEditModeActive(editing: Boolean) {
        val editingOverPage = editing && barHasPage
        editOverlay.visibility = if (editingOverPage) View.VISIBLE else View.GONE
        overflowButton.visibility = if (editingOverPage) View.GONE else View.VISIBLE
        if (editing) {
            eraseButton.visibility = View.GONE
            shieldView.visibility = View.GONE
            castButton.visibility = View.GONE
            showPageIcons(false)
        } else {
            val visibility = if (barHasPage) View.VISIBLE else View.GONE
            eraseButton.visibility = visibility
            shieldView.visibility = visibility
            castButton.visibility = visibility
            showPageIcons(barHasPage)
        }
        clearButton.setBackgroundResource(if (editing) R.drawable.clear_button_circle_background else 0)
        if (!editing) {
            showSuggestions("", null)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        SettingsStorage.unregisterChangeListener(requireActivity(), siteSettingsListener)
        searchSuggestClient.shutdown()
        fieztaBrowser.removeFromScreen()
        fieztaBrowser.policy.microphonePrompt = null
        browser.destroy()
    }

    private fun updateClearButtonVisibility() {
        clearButton.visibility = if (editText.hasFocus() && editText.length() > 0) View.VISIBLE else View.GONE
    }

    private fun hideKeyboard(editTextURL: EditText) {
        val imm = editTextURL.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager?
        imm?.hideSoftInputFromWindow(editTextURL.windowToken, 0)
    }

    private fun onDone(editText: EditText) {
        browser.navigation.load(editText.text.toString())
    }

    protected fun open(url: String) {
        browser.navigation.open(url)
    }

    override fun onResume() {
        super.onResume()
        webView.requestFocus()
    }

    override fun onPause() {
        super.onPause()
        browser.page.flushCookies()
    }

    protected fun focusPage() {
        webView.requestFocus()
    }

    override fun onBookmarkSelected(bookmark: Bookmark) {
        open(bookmark.url!!)
    }

    override fun onBookmarkFragmentClose() {
        hideFullScreenPanel(BOOKMARKS_FRAGMENT_TAG)
    }

    override fun onHistoryVisitSelected(url: String) {
        hideFullScreenPanel(HISTORY_FRAGMENT_TAG)
        open(url)
    }

    override fun onHistoryClose() {
        hideFullScreenPanel(HISTORY_FRAGMENT_TAG)
    }

    private fun showBookmarksScreen() {
        showFullScreenPanel(BOOKMARKS_FRAGMENT_TAG) { BookmarksFragment() }
    }

    private fun showHistoryScreen() {
        showFullScreenPanel(HISTORY_FRAGMENT_TAG) { HistoryFragment() }
    }

    private fun showFullScreenPanel(tag: String, create: () -> Fragment) {
        if (!isAdded || view == null) return
        requireView().findViewById<View>(R.id.full_screen_view).visibility = View.VISIBLE
        val panel = childFragmentManager.findFragmentByTag(tag) ?: create()
        childFragmentManager.beginTransaction()
            .replace(R.id.full_screen_view, panel, tag)
            .setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
            .commitAllowingStateLoss()
    }

    private fun hideFullScreenPanel(tag: String) {
        if (isAdded) {
            requireView().findViewById<View>(R.id.full_screen_view).visibility = View.GONE
            childFragmentManager.findFragmentByTag(tag)?.let { oldFragment ->
                childFragmentManager.beginTransaction()
                    .remove(oldFragment)
                    .setCustomAnimations(android.R.animator.fade_in, android.R.animator.fade_out)
                    .commitAllowingStateLoss()
            }
        }
        focusPage()
    }

    private fun fetchSuggestions(query: String) {
        if (!editText.hasFocus()) {
            showSuggestions("", null)
            return
        }
        if (!BrowserSettings.isSearchSuggestionsEnabled(requireContext()) || query.trim().isEmpty()) {
            showSuggestions(query, null)
            return
        }
        searchSuggestClient.fetch(fieztaBrowser.searchEngines.fallback.suggestionsUrl(query)) { suggestions ->
            if (isAdded && editText.hasFocus()) {
                showSuggestions(query, suggestions)
            }
        }
    }

    private fun showSuggestions(query: String?, networkSuggestions: List<String>?) {
        val literal = query?.trim() ?: ""
        val any = literal.isNotEmpty()
        suggestionsContainer.visibility = if (any) View.VISIBLE else View.GONE
        if (!any) {
            return
        }
        for (i in suggestionRows.indices) {
            val isLiteral = i == 0
            val suggestion: String? = when {
                isLiteral -> literal
                networkSuggestions != null && i - 1 < networkSuggestions.size -> networkSuggestions[i - 1]
                else -> null
            }
            if (suggestion == null) {
                suggestionRows[i].visibility = View.GONE
                continue
            }
            suggestionRows[i].visibility = View.VISIBLE
            suggestionTextViews[i].text = suggestion
            suggestionRows[i].setOnClickListener {
                hideKeyboard(editText)
                open(fieztaBrowser.searchEngines.fallback.searchUrl(suggestion))
                editText.clearFocus()
                webView.visibility = View.VISIBLE
                webView.requestFocus()
            }
            suggestionFillButtons[i].visibility = if (isLiteral) View.GONE else View.VISIBLE
            suggestionFillButtons[i].setOnClickListener {
                editText.setText(suggestion)
                editText.setSelection(suggestion.length)
            }
        }
    }

    private val browserListener = object : NavigationListener, PageListener {

        override fun onRequestBlocked(url: String) {
            blockedCount.incrementAndGet()
        }

        override fun onIconReceived(url: String?, icon: Bitmap) {
            currentFavicon = icon
        }

        override fun onMainFrameRequested(url: String) {
            editText.setText(url)
        }

        override fun onNavigationStarted(
            transaction: NavigationTransaction, url: String, favicon: Bitmap?, isErrorDocument: Boolean
        ) {
            currentFavicon = null
            blockedCount.set(0)
            if (!isErrorDocument) {
                pageHadError = false
            }
            if ("about:blank" == url) {
                return
            }
            webView.visibility = View.VISIBLE
            updateBarState(true)
        }

        override fun onPageFinished(url: String?, isErrorDocument: Boolean) {
            if ("about:blank" == url) {
                return
            }
            editText.setText(url)
            updateShieldIcon(url, pageHadError)
            Timber.tag(TAG).d("page finished $url")
            sharedPrefs.edit().putString(HOME_URL, url).commit()
        }

        override fun onUrlChanged(url: String, kind: UrlChangeKind) {
            if ("about:blank" == url || editText.hasFocus()) return
            editText.setText(url)
            updateShieldIcon(url, pageHadError)
            updateMicrophoneIcon()
        }

        override fun onNavigationFailed(transaction: NavigationTransaction, failure: NavigationFailure) {
            pageHadError = true
            updateShieldIcon(transaction.currentUrl, true)
        }

        override fun onLoadingChanged(state: LoadingState) {
            progressBar.visibility = if (state.isLoading) View.VISIBLE else View.GONE
            progressBar.isIndeterminate = state.progress <= 0
            if (state.progress > 0) progressBar.progress = state.progress
        }

        override fun onSchemeFallback(url: String, host: String?) {
            if (!isAdded) return
            AlertDialog.Builder(requireActivity(), R.style.DialogStyle)
                .setMessage(R.string.browser_http_fallback_notice)
                .setPositiveButton(R.string.browser_http_fallback_keep_https) { _, _ ->
                    Timber.tag(TAG).d("http fallback: back to https, pinned $host")
                    browser.navigation.pinToHttps(host)
                    browser.navigation.open(Uri.parse(url).buildUpon().scheme("https").build().toString())
                }
                .setNegativeButton(android.R.string.ok, null)
                .show()
        }

        override fun onExternalLinkBlocked(url: String, failure: NavigationFailure) {
            Toast.makeText(activity, R.string.browser_external_app_missing, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val BOOKMARKS_FRAGMENT_TAG = "bookmarks"
        private const val HISTORY_FRAGMENT_TAG = "history"
        private const val HOME_URL = "home_url"
        private const val PREFS = "phone_prefs"
        private const val PHONE_SUGGEST_DEBOUNCE_MILLIS = 300L
        private const val PHONE_SUGGEST_MAX_RESULTS = 4
    }
}
