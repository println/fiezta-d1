package proto.media.fiezta.support.webviewex.speech

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

internal class PageSpeechBridge(
    private val onStart: (language: String) -> Unit,
    private val onStop: () -> Unit
) {

    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun start(language: String) {
        main.post { onStart(language) }
    }

    @JavascriptInterface
    fun stop() {
        main.post(onStop)
    }
}
