package proto.media.hyflex.api

import proto.media.hyflex.microphone.PageSpeechRecognizer

enum class RenderGoneResponse { DESTROY, RECREATE }

interface HyflexPolicy {
    fun prefersDesktop(host: String?): Boolean = false
    fun stripWebViewMarker(host: String?): Boolean = true
    fun thirdPartyCookiesAllowed(): Boolean = false
    fun isDebuggable(): Boolean = false
    fun isRequestBlocked(url: String, pageHost: String?): Boolean = false
    fun requestMicrophone(host: String, answer: (Boolean) -> Unit) = answer(false)
    fun pageSpeechRecognizer(): PageSpeechRecognizer? = null
    fun initialUrl(): String? = null
    fun fallbackUrl(): String? = null
    fun onRenderProcessGone(): RenderGoneResponse = RenderGoneResponse.RECREATE
}
