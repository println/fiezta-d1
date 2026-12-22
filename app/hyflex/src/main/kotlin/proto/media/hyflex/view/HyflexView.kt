package proto.media.hyflex.view

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.HyflexChromeClient

open class HyflexView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var browser: HyflexBrowser? = null
        private set

    val pageView: View?
        get() = browser?.webView

    val chromeClient: HyflexChromeClient?
        get() = browser?.chromeClient

    private var windowContext: Context = context
    private var awayWhileHidden = false

    fun attach(browser: HyflexBrowser, windowContext: Context = context) {
        if (this.browser !== browser) detach()
        this.browser = browser
        this.windowContext = windowContext
        awayWhileHidden = false
        browser.attachTo(this, windowContext)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        val current = browser ?: return
        if (visibility != VISIBLE && current.isAttachedTo(this)) {
            awayWhileHidden = current.leaveHiddenScreen()
        } else if (visibility == VISIBLE && awayWhileHidden) {
            awayWhileHidden = false
            current.attachTo(this, windowContext)
        }
    }

    fun detach() {
        val current = browser ?: return
        browser = null
        awayWhileHidden = false
        if (!current.isAttachedTo(this)) return
        current.chromeClient?.unbindViews()
        current.detachFromScreen()
    }

    fun bindVideoChrome(nonVideoView: View?, videoContainer: ViewGroup?, loadingView: View?) {
        chromeClient?.bindViews(nonVideoView, videoContainer, loadingView, browser?.webView)
    }
}
