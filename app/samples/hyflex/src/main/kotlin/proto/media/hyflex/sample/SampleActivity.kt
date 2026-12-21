package proto.media.hyflex.sample

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.view.HyflexView
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.api.MediaListener
import proto.media.hyflex.api.NavigationListener
import proto.media.hyflex.api.PageListener
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.pagescripts.PageCallbacks
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.UrlChangeKind
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.scripts.PageScript
import proto.media.hyflex.scripts.RunAt
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import timber.log.Timber

class SampleActivity : Activity() {

    private lateinit var browser: HyflexBrowser
    private lateinit var address: EditText
    private lateinit var log: TextView
    private lateinit var lab: LabServer
    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Timber.forest().isEmpty()) Timber.plant(Timber.DebugTree())
        lab = LabServer(assets).apply { start() }
        val slot = HyflexView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(addressBar())
            addView(slot, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(logPanel(), LinearLayout.LayoutParams(MATCH_PARENT, dp(220)))
        }
        val fullScreenSlot = FrameLayout(this)
        setContentView(FrameLayout(this).apply {
            addView(page)
            addView(fullScreenSlot)
        })
        browser = HyflexBrowser(this).apply {
            searchUrl = { query -> "https://duckduckgo.com/?q=" + URLEncoder.encode(query, "UTF-8") }
            policy = SamplePolicy
        }
        browser.navigation.addListener(listener)
        browser.page.addListener(listener)
        browser.media.addListener(listener)
        browser.scripts.addBridge("nativecallbacks", PageCallbacks(videoCallbacks))
        slot.attach(browser)
        slot.bindVideoChrome(page, fullScreenSlot, null)
        record("lab ${lab.origin}")
        openLab()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val command = intent.getStringExtra("command") ?: return
        val argument = intent.getStringExtra("argument")
        record("command $command ${argument.orEmpty()}")
        when (command) {
            "navigate" -> browser.navigation.load(argument ?: return)
            "open" -> browser.navigation.open(lab.origin + (argument ?: "/lab"))
            "back" -> browser.navigation.goBack()
            "forward" -> browser.navigation.goForward()
            "reload" -> browser.navigation.reload()
            "stop" -> browser.navigation.stop()
            "play" -> browser.media.play()
            "pause" -> browser.media.pause()
            "seekTo" -> browser.media.seekTo(argument?.toInt() ?: 0)
            "seekBy" -> browser.media.seekBy(argument?.toInt() ?: 0)
            "mediaStop" -> browser.media.stop()
            "next" -> browser.media.nextTrack()
            "previous" -> browser.media.previousTrack()
            "observe" -> browser.media.observe()
            "type" -> browser.page.enterText(argument.orEmpty())
            "enter" -> browser.page.sendEnter()
            "aspect" -> browser.page.setAspectRatio(argument ?: "contain")
            "fullscreen" -> browser.page.requestFullScreen()
            "key" -> browser.input.sendKey(KeyEvent.keyCodeFromString(argument ?: return))
            "addScript" -> addScript(RunAt.valueOf(argument ?: return))
            "removeScript" -> addedScripts.remove(RunAt.valueOf(argument ?: return))?.remove()
        }
    }

    private val addedScripts = mutableMapOf<RunAt, PageScript>()

    private fun addScript(runAt: RunAt) {
        val source = "(window.scriptRuns = window.scriptRuns || []).push('${runAt.name} ' + document.readyState)"
        addedScripts[runAt] = browser.scripts.add(source, runAt)
    }

    override fun onDestroy() {
        browser.destroy()
        lab.stop()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && browser.navigation.goBack()) return true
        return super.onKeyDown(keyCode, event)
    }

    private fun addressBar() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        address = EditText(context).apply {
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ ->
                browser.navigation.load(text.toString())
                true
            }
        }
        addView(address)
        addView(HorizontalScrollView(context).apply {
            addView(LinearLayout(context).apply {
                addView(button("Lab") { openLab() })
                addView(button("◀") { browser.navigation.goBack() })
                addView(button("▶") { browser.navigation.goForward() })
                addView(button("⟳") { browser.navigation.reload() })
                addView(button("YouTube") { browser.navigation.load("m.youtube.com") })
                addView(button("Clear log") { log.text = "" })
            })
        })
    }

    private fun logPanel() = ScrollView(this).apply {
        setBackgroundColor(Color.BLACK)
        log = TextView(context).apply {
            setTextColor(Color.rgb(200, 230, 200))
            textSize = 11f
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        addView(log, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun openLab() {
        browser.navigation.load("${lab.origin}/lab")
    }

    private fun record(event: String) {
        Timber.tag(TAG).d(event)
        log.append("${clock.format(Date())}  $event\n")
        (log.parent as ScrollView).post { (log.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private val listener = object : NavigationListener, PageListener, MediaListener {
        override fun onUrlChanged(url: String, kind: UrlChangeKind) {
            if (!address.hasFocus()) address.setText(url)
            record("url $kind $url")
        }

        override fun onNavigationStarted(transaction: NavigationTransaction, url: String, favicon: Bitmap?, isErrorDocument: Boolean) =
            record("started #${transaction.id} ${transaction.origin} ${transaction.state} error=$isErrorDocument $url")

        override fun onPageFinished(url: String?, isErrorDocument: Boolean) =
            record("finished error=$isErrorDocument $url")

        override fun onNavigationFailed(transaction: NavigationTransaction, failure: NavigationFailure) =
            record("failed #${transaction.id} ${failure.kind} ${transaction.currentUrl}")

        override fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) =
            record("stage $stage ${documentId.take(8)} $url")

        override fun onSchemeFallback(url: String, host: String?) = record("http fallback $url")

        override fun onExternalLinkBlocked(url: String, failure: NavigationFailure) =
            record("external blocked ${failure.kind} $url")

        override fun onLoadingChanged(state: LoadingState) {
            if (state.isLoading != loading) record("loading ${state.isLoading}")
            loading = state.isLoading
        }

        override fun onMediaStateChanged(media: MediaState) {
            val duration = media.durationSeconds?.let { "%.0f".format(Locale.US, it) } ?: "-"
            record(
                "state ${media.presence} ${media.playback} ${"%.1f".format(Locale.US, media.positionSeconds)}/$duration " +
                    "title=${media.metadata.title} artist=${media.metadata.artist} art=${media.metadata.artworkUrl ?: "-"} " +
                    "actions=${media.actions.joinToString(",") { it.jsName }}"
            )
        }

        override fun onPlaybackVerdict(playback: PlaybackSnapshot) = record("verdict ${playback.verdict}")

        override fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) {
            if (event != MediaElementEvent.TIME_UPDATE) record("media $event ${"%.1f".format(Locale.US, positionSeconds)}")
        }
    }

    private var loading = false

    private val videoCallbacks = object : PageCallbacks.JSCallbacks {
        override fun onVideoElementDiscovered() = record("media discovered")
        override fun onFullScreenUnavailable() = record("fullscreen unavailable")
        override fun onShowKeyboardFromJS(oldText: String) = Unit
        override fun onHideKeyboardFromJS() = Unit
    }

    private object SamplePolicy : HyflexPolicy


    private companion object {
        const val TAG = "HyflexSample"
    }
}
