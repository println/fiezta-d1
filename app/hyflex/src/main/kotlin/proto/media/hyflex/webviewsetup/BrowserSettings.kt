package proto.media.hyflex.webviewsetup

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.api.HyflexGearhead
import proto.media.hyflex.navigation.UserAgentPolicy

internal object BrowserSettings {

    @SuppressLint("SetJavaScriptEnabled")
    fun apply(view: WebView, allowUniversalFileAccess: Boolean, policy: HyflexPolicy, gearhead: HyflexGearhead?) {
        with(view.settings) {
            javaScriptEnabled = true
            allowFileAccess = true
            domStorageEnabled = true
            allowFileAccessFromFileURLs = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            if (allowUniversalFileAccess) allowUniversalAccessFromFileURLs = true
        }
        gearhead?.configure(view.settings)
        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(view, policy.thirdPartyCookiesAllowed())
        WebView.setWebContentsDebuggingEnabled(policy.isDebuggable())
    }

    fun applyUserAgent(context: Context, view: WebView, wantDesktop: Boolean, stripWebViewMarker: Boolean) {
        val desired = UserAgentPolicy.userAgentFor(wantDesktop, stripWebViewMarker, WebSettings.getDefaultUserAgent(context))
        if (view.settings.userAgentString != desired) view.settings.userAgentString = desired
        if (stripWebViewMarker) hideWebViewBrand(view)
    }

    private fun hideWebViewBrand(view: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        val current = WebSettingsCompat.getUserAgentMetadata(view.settings)
        val brands = current.brandVersionList.map { brand ->
            UserAgentMetadata.BrandVersion.Builder()
                .setBrand(UserAgentPolicy.clientHintBrand(brand.brand))
                .setMajorVersion(brand.majorVersion)
                .setFullVersion(brand.fullVersion)
                .build()
        }
        if (brands == current.brandVersionList) return
        WebSettingsCompat.setUserAgentMetadata(view.settings, UserAgentMetadata.Builder(current).setBrandVersionList(brands).build())
    }
}
