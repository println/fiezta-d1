package proto.media.hyflex.api

import proto.media.hyflex.microphone.PageSpeechRecognizer

enum class RenderGoneResponse { DESTROY, RECREATE }

interface HyflexPolicy {
    fun prefersDesktop(host: String?): Boolean = false
    fun stripWebViewMarker(): Boolean = false
    fun thirdPartyCookiesAllowed(): Boolean = false
    fun isDebuggable(): Boolean = false
    fun isRequestBlocked(url: String, pageHost: String?): Boolean = false
    fun microphoneAllowed(pageUrl: String): Boolean = false
    fun rememberMicrophoneAllowed(host: String) = Unit
    fun askMicrophone(host: String, answer: (Boolean) -> Unit): Boolean = false
    fun pageSpeechRecognizer(): PageSpeechRecognizer? = null
    fun initialUrl(): String? = null
    fun fallbackUrl(): String? = null
    fun onRenderProcessGone(): RenderGoneResponse = RenderGoneResponse.RECREATE
}
