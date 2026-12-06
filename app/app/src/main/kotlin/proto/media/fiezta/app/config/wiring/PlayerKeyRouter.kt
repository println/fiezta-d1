package proto.media.fiezta.app.config.wiring

import android.util.Log
import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser

class PlayerKeyRouter(private val currentBrowser: () -> FieztaBrowser?) {

    fun onKey(event: KeyEvent): Boolean {
        val browser = currentBrowser()
        val inForeground = browser != null && browser.hasWindowFocus()
        Log.i(TAG, "Player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browserInForeground=$inForeground")
        if (browser == null || !inForeground) return false
        browser.dispatchKey(event)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
