package proto.media.hyflex.microphone

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import timber.log.Timber

internal class PageSpeechBridge(
    private val onStart: (language: String) -> Unit,
    private val onStop: () -> Unit
) {

    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun start(language: String) {
        Timber.tag(TAG).d("page asked for speech in $language")
        main.post { onStart(language) }
    }

    @JavascriptInterface
    fun stop() {
        Timber.tag(TAG).d("page stopped speech")
        main.post(onStop)
    }

    private companion object {
        const val TAG = "HyflexSpeech"
    }
}
