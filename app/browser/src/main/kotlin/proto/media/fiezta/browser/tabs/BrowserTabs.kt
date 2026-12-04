package proto.media.fiezta.browser.tabs

import java.util.concurrent.ConcurrentHashMap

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

    fun send(url: String, to: BrowserTab): Boolean {
        val load = openTabs[to] ?: return false
        load(url)
        return true
    }
}
