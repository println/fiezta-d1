package proto.media.fiezta.app.config.wiring

import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.BrowserPresence
import timber.log.Timber

class PlayerKeyRouter(private val currentBrowser: () -> FieztaBrowser?) {

    fun onKey(event: KeyEvent, commandId: String): Boolean {
        val browser = currentBrowser()
        val inForeground = browser?.presence == BrowserPresence.FOREGROUND
        Timber.tag(TAG).i("[$commandId] player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browserInForeground=$inForeground")
        if (browser == null || !inForeground) return false
        browser.dispatchKey(event, commandId)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
