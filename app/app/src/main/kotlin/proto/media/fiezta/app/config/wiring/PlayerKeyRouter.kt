package proto.media.fiezta.app.config.wiring

import android.view.KeyEvent
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.BrowserPresence
import timber.log.Timber

class PlayerKeyRouter(private val currentBrowser: () -> FieztaBrowser?) {

    fun onKey(event: KeyEvent, commandId: String): Boolean {
        val browser = currentBrowser()
        val presence = browser?.presence
        val onCarScreen = presence == BrowserPresence.FOREGROUND || presence == BrowserPresence.ON_SCREEN
        Timber.tag(TAG).i("[$commandId] player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browser=$presence")
        if (browser == null || !onCarScreen) return false
        browser.dispatchKey(event, commandId)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
