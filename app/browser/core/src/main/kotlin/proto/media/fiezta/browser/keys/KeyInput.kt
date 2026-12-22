package proto.media.fiezta.browser.keys

import android.view.KeyEvent

interface KeyInput {
    fun sendKey(keyCode: Int, metaState: Int = 0) {
        dispatchKey(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
        dispatchKey(KeyEvent(0, 0, KeyEvent.ACTION_UP, keyCode, 0, metaState))
    }

    fun dispatchKey(event: KeyEvent)
}
