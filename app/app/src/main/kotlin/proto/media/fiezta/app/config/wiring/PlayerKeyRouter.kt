package proto.media.fiezta.app.config.wiring

import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import timber.log.Timber

class PlayerKeyRouter(private val currentBrowser: () -> FieztaBrowser?) {

    fun onKey(event: KeyEvent): Boolean {
        val browser = currentBrowser()
        val inForeground = browser != null && browser.hasWindowFocus()
        Timber.tag(TAG).i("Player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browserInForeground=$inForeground")
        if (browser == null || !inForeground) return false
        browser.dispatchKey(event)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
