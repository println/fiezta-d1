package proto.media.fiezta.browser.media

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

internal class MediaQueueBridge(private val onQueue: (json: String) -> Unit) {

    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onQueue(json: String) {
        mainHandler.post { onQueue.invoke(json) }
    }

    companion object {
        const val NAME = "fieztaqueue"
    }
}
