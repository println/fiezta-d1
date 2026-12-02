package proto.media.fiezta.hyflex.internal

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import proto.media.fiezta.hyflex.HyflexConfig
import proto.media.fiezta.hyflex.HyflexHost
import proto.media.fiezta.hyflex.gearhead.HyflexGearhead
import proto.media.fiezta.hyflex.navigation.UserAgentPolicy

internal object BrowserSettings {

    @SuppressLint("SetJavaScriptEnabled")
    fun apply(view: WebView, config: HyflexConfig, host: HyflexHost, gearhead: HyflexGearhead?) {
        with(view.settings) {
            javaScriptEnabled = true
            allowFileAccess = true
            domStorageEnabled = true
            allowFileAccessFromFileURLs = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            if (config.allowUniversalFileAccess) allowUniversalAccessFromFileURLs = true
        }
        gearhead?.configure(view.settings)
        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(view, host.thirdPartyCookiesAllowed())
        WebView.setWebContentsDebuggingEnabled(host.isDebuggable())
    }

    fun applyUserAgent(context: Context, view: WebView, wantDesktop: Boolean, stripWebViewMarker: Boolean) {
        val desired = UserAgentPolicy.userAgentFor(wantDesktop, stripWebViewMarker, WebSettings.getDefaultUserAgent(context))
        if (view.settings.userAgentString != desired) view.settings.userAgentString = desired
    }
}
