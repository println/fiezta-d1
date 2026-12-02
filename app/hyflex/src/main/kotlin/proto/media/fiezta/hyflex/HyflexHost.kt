package proto.media.fiezta.hyflex

interface HyflexHost {
    fun prefersDesktop(host: String?): Boolean
    fun stripWebViewMarker(): Boolean
    fun thirdPartyCookiesAllowed(): Boolean
    fun isDebuggable(): Boolean = false
    fun isRequestBlocked(url: String, pageHost: String?): Boolean = false
    fun onRequestBlocked(url: String) = Unit
    fun microphoneAllowed(pageUrl: String): Boolean = false
    fun rememberMicrophoneAllowed(host: String) = Unit
}
