package proto.media.hyflex.pagescripts

import android.webkit.WebView
import androidx.webkit.NavigationListener
import androidx.webkit.Page
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

internal object NativePageEvents {

    fun install(webView: WebView, onDomContentLoaded: () -> Unit, onLoad: () -> Unit): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.NAVIGATION_LISTENER_V1)) return false
        WebViewCompat.addNavigationListener(webView, object : NavigationListener {
            override fun onPageDomContentLoadedEvent(page: Page) = onDomContentLoaded()
            override fun onPageLoadEvent(page: Page) = onLoad()
        })
        return true
    }
}
