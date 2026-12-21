package proto.media.fiezta.browser.plugins

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import proto.media.fiezta.support.plugins.contract.PluginPageListener
import timber.log.Timber

class PluginHandlersBridge(
    private val listener: PluginPageListener,
    private val message: (text: String) -> Unit,
    private val track: (json: String) -> Unit = {}
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var lastEvents: Set<String>? = null

    @JavascriptInterface
    fun onHandlersChanged(names: String) {
        val events = names.split(',').filter { it.isNotEmpty() }.toSet()
        if (events != lastEvents) Timber.tag(TAG).d("plugin handles $events")
        lastEvents = events
        mainHandler.post { listener.onHandlersChanged(events) }
    }

    @JavascriptInterface
    fun onEventReceived(name: String, by: String, commandId: String) {
        Timber.tag(TAG).d("[$commandId] event received: $name, handledBy=$by")
    }

    @JavascriptInterface
    fun onTrack(json: String) {
        mainHandler.post { track(json) }
    }

    @JavascriptInterface
    fun showToast(text: String) {
        mainHandler.post { message(text) }
    }

    @JavascriptInterface
    fun feedback(name: String, defaultText: String) {
        mainHandler.post { message(defaultText) }
    }

    @JavascriptInterface
    fun onVoiceSearchProgress(id: String, generation: String, stage: String) {
        val requestId = id.toLongOrNull()
        val documentGeneration = generation.toLongOrNull()
        if (requestId == null || documentGeneration == null) {
            Timber.tag(TAG).d("voice search progress dropped: id=$id generation=$generation")
            return
        }
        mainHandler.post { listener.onVoiceSearchProgress(requestId, documentGeneration, stage) }
    }

    companion object {
        const val NAME = "fieztaplugins"
        private const val TAG = "PluginHandlersBridge"
    }
}
