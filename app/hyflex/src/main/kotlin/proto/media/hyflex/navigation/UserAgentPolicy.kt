package proto.media.hyflex.navigation

object UserAgentPolicy {

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val WEBVIEW_MARKERS = listOf("; wv", " Version/4.0")
    private const val WEBVIEW_BRAND = "Android WebView"
    private const val CHROME_BRAND = "Google Chrome"

    fun userAgentFor(wantDesktop: Boolean, stripWebViewMarker: Boolean, defaultUserAgent: String): String = when {
        wantDesktop -> DESKTOP_USER_AGENT
        stripWebViewMarker -> WEBVIEW_MARKERS.fold(defaultUserAgent) { agent, marker -> agent.replace(marker, "") }
        else -> defaultUserAgent
    }

    fun clientHintBrand(brand: String): String = if (brand == WEBVIEW_BRAND) CHROME_BRAND else brand
}
