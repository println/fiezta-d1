package proto.media.fiezta.browser.car

import android.view.KeyEvent
import proto.media.fiezta.browser.permissions.MicrophoneChoice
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
    fun onMicrophoneRequested(host: String, answer: (MicrophoneChoice?) -> Unit)
    val pageSpeechRecognizer: PageSpeechRecognizer?
}
