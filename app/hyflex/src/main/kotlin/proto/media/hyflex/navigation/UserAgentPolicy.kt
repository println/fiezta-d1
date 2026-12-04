package proto.media.hyflex.navigation

object UserAgentPolicy {

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val WEBVIEW_MARKERS = listOf("; wv", " Version/4.0")

    fun userAgentFor(wantDesktop: Boolean, stripWebViewMarker: Boolean, defaultUserAgent: String): String = when {
        wantDesktop -> DESKTOP_USER_AGENT
        stripWebViewMarker -> WEBVIEW_MARKERS.fold(defaultUserAgent) { agent, marker -> agent.replace(marker, "") }
        else -> defaultUserAgent
    }
}
