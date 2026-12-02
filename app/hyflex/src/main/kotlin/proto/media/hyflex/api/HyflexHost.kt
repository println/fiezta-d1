package proto.media.hyflex.api

interface HyflexHost {
    fun prefersDesktop(host: String?): Boolean = false
    fun stripWebViewMarker(): Boolean = false
    fun thirdPartyCookiesAllowed(): Boolean = false
    fun isDebuggable(): Boolean = false
    fun isRequestBlocked(url: String, pageHost: String?): Boolean = false
    fun onRequestBlocked(url: String) = Unit
    fun microphoneAllowed(pageUrl: String): Boolean = false
    fun rememberMicrophoneAllowed(host: String) = Unit
}
