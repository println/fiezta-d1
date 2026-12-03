package proto.media.fiezta.browser.car

import android.view.KeyEvent
import proto.media.hyflex.microphone.PageSpeechRecognizer

interface CarBrowserUi {
    fun onShowKeyboardFromJS(oldText: String)
    fun onHideKeyboardFromJS()
    fun onVideoElementDiscovered()
    fun onFullScreenUnavailable()
    fun onPageLoadingChanged(loading: Boolean)
    fun onUnhandledKeyEvent(event: KeyEvent)
    fun onWebViewRecreated()
    fun onExternalLinkRequested(url: String)
    fun onMicrophoneRequested(host: String, answer: (Boolean) -> Unit)
    val pageSpeechRecognizer: PageSpeechRecognizer?
}
