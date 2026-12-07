package proto.media.fiezta.browser.tabs

import java.util.concurrent.ConcurrentHashMap
import timber.log.Timber

enum class BrowserTab { PHONE, CAR }

object BrowserTabs {

    private val openTabs = ConcurrentHashMap<BrowserTab, (String) -> Unit>()

    fun open(tab: BrowserTab, load: (String) -> Unit) {
        openTabs[tab] = load
    }

    fun close(tab: BrowserTab, load: (String) -> Unit) {
        openTabs.remove(tab, load)
    }

    fun isOpen(tab: BrowserTab): Boolean = openTabs.containsKey(tab)

    private const val TAG = "BrowserTabs"

    fun send(url: String, to: BrowserTab): Boolean {
        val load = openTabs[to] ?: return false.also { Timber.tag(TAG).d("$to tab is closed, nothing sent") }
        Timber.tag(TAG).d("sent to the $to tab")
        load(url)
        return true
    }
}
