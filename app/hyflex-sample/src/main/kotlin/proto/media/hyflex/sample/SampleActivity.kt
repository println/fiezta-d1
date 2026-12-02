package proto.media.hyflex.sample

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.Log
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
import proto.media.hyflex.HyflexView
import proto.media.hyflex.api.HyflexHost
import proto.media.hyflex.api.HyflexListener
import proto.media.hyflex.api.LoadingState
import proto.media.hyflex.api.MediaState
import proto.media.hyflex.api.PlaybackSnapshot
import proto.media.hyflex.media.MediaElementEvent
import proto.media.hyflex.media.fullscreen.JavascriptCallback
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.UrlChangeKind
import proto.media.hyflex.pagescripts.DocumentStage
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SampleActivity : Activity() {

    private lateinit var browser: HyflexView
    private lateinit var address: EditText
    private lateinit var log: TextView
    private lateinit var lab: LabServer
    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lab = LabServer(assets).apply { start() }
        val slot = FrameLayout(this)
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
        browser = HyflexView(this).apply {
            searchUrl = { query -> "https://duckduckgo.com/?q=" + URLEncoder.encode(query, "UTF-8") }
            host = SampleHost
        }
        browser.observe(listener)
        browser.addBridge("nativecallbacks", JavascriptCallback(videoCallbacks))
        browser.attach(slot, this)
        browser.bindVideoChrome(page, fullScreenSlot, null)
        record("lab ${lab.origin}")
        openLab()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val command = intent.getStringExtra("command") ?: return
        val argument = intent.getStringExtra("argument")
        record("command $command ${argument.orEmpty()}")
        when (command) {
            "navigate" -> browser.navigate(argument ?: return)
            "open" -> browser.open(lab.origin + (argument ?: "/lab"))
            "back" -> browser.goBack()
            "forward" -> browser.goForward()
            "reload" -> browser.reload()
            "stop" -> browser.stopLoading()
            "play" -> browser.mediaPlay()
            "pause" -> browser.mediaPause()
            "seekTo" -> browser.mediaSeekTo(argument?.toInt() ?: 0)
            "seekBy" -> browser.mediaSeekBy(argument?.toInt() ?: 0)
            "mediaStop" -> browser.mediaStop()
            "next" -> browser.mediaNextTrack()
            "previous" -> browser.mediaPreviousTrack()
            "observe" -> browser.observeMedia()
            "type" -> browser.enterKeyboardText(argument.orEmpty())
            "enter" -> browser.sendKeyboardEnter()
            "aspect" -> browser.setAspectRatio(argument ?: "contain")
            "fullscreen" -> browser.requestFullScreen()
        }
    }

    override fun onDestroy() {
        browser.destroy()
        lab.stop()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && browser.goBack()) return true
        return super.onKeyDown(keyCode, event)
    }

    private fun addressBar() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        address = EditText(context).apply {
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ ->
                browser.navigate(text.toString())
                true
            }
        }
        addView(address)
        addView(HorizontalScrollView(context).apply {
            addView(LinearLayout(context).apply {
                addView(button("Lab") { openLab() })
                addView(button("◀") { browser.goBack() })
                addView(button("▶") { browser.goForward() })
                addView(button("⟳") { browser.reload() })
                addView(button("YouTube") { browser.navigate("m.youtube.com") })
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
        browser.navigate("${lab.origin}/lab")
    }

    private fun record(event: String) {
        Log.d(TAG, event)
        log.append("${clock.format(Date())}  $event\n")
        (log.parent as ScrollView).post { (log.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private val listener = object : HyflexListener {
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

    private val videoCallbacks = object : JavascriptCallback.JSCallbacks {
        override fun onVideoElementDiscovered() = record("media discovered")
        override fun onFullScreenUnavailable() = record("fullscreen unavailable")
        override fun onShowKeyboardFromJS(oldText: String) = Unit
        override fun onHideKeyboardFromJS() = Unit
    }

    private object SampleHost : HyflexHost {
        override fun stripWebViewMarker() = true
        override fun isDebuggable() = true
    }


    private companion object {
        const val TAG = "HyflexSample"
    }
}
