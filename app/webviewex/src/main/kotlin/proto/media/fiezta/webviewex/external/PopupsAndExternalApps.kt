package proto.media.fiezta.webviewex.external

import android.content.Context
import android.os.Handler
import android.os.Message
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import proto.media.fiezta.webviewex.WebViewExListener
import proto.media.fiezta.webviewex.navigation.NavigationFailure
import proto.media.fiezta.webviewex.navigation.WindowAction
import proto.media.fiezta.webviewex.navigation.WindowMode
import proto.media.fiezta.webviewex.navigation.WindowPolicy

internal class PopupsAndExternalApps(
    private val context: Context,
    private val handler: Handler,
    private val externalHandler: ExternalSchemeHandler,
    private val windowMode: WindowMode,
    private val allowsExternalApps: Boolean,
    private val listeners: List<WebViewExListener>,
    private val openInPage: (String) -> Unit
) {

    fun isExternal(url: String): Boolean = ExternalSchemePolicy.classify(url) != UrlKind.WEB

    fun openExternal(url: String) {
        if (!allowsExternalApps) {
            listeners.forEach { it.onExternalLinkBlocked(url, NavigationFailure.UnsupportedScheme) }
            return
        }
        when (val next = ExternalSchemePolicy.followUp(externalHandler.handle(url), FallbackTarget.PAGE)) {
            ExternalFollowUp.None -> Unit
            ExternalFollowUp.AppMissing -> notifyAppMissing(url)
            is ExternalFollowUp.LoadInPage -> openInPage(next.url)
            is ExternalFollowUp.OpenInSystemBrowser ->
                if (!externalHandler.openInSystemBrowser(next.url)) notifyAppMissing(url)
        }
    }

    fun createWindow(isUserGesture: Boolean, resultMsg: Message): Boolean {
        if (WindowPolicy.decide(windowMode, isUserGesture) == WindowAction.DENY) return false
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
        val popup = WebView(context)
        popup.webViewClient = PopupClient(popup)
        transport.webView = popup
        resultMsg.sendToTarget()
        return true
    }

    private fun openFromPopup(url: String) {
        when {
            ExternalSchemePolicy.isWebUrl(url) -> openInPage(url)
            isExternal(url) -> openExternal(url)
        }
    }

    private fun notifyAppMissing(url: String) =
        listeners.forEach { it.onExternalLinkBlocked(url, NavigationFailure.AppNotInstalled) }

    private inner class PopupClient(private val popup: WebView) : WebViewClient() {
        private var delivered = false

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            deliver(request.url.toString())
            return true
        }

        private fun deliver(url: String) {
            if (delivered || url.isBlank() || url == BLANK) return
            delivered = true
            handler.post {
                openFromPopup(url)
                popup.destroy()
            }
        }
    }

    private companion object {
        const val BLANK = "about:blank"
    }
}
