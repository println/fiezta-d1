package proto.media.fiezta.browser.keys

import android.view.KeyEvent

fun interface KeyHandler {
    fun handle(event: KeyEvent): Boolean
}

class KeyHandlerChain : KeyHandler {

    private val handlers = mutableListOf<KeyHandler>()

    fun add(handler: KeyHandler) {
        handlers.add(handler)
    }

    fun remove(handler: KeyHandler) {
        handlers.remove(handler)
    }

    override fun handle(event: KeyEvent) = handlers.any { it.handle(event) }
}

abstract class KeyPressHandler : KeyHandler {

    private val pressed = mutableSetOf<Int>()

    override fun handle(event: KeyEvent): Boolean = when (event.action) {
        KeyEvent.ACTION_DOWN ->
            if (event.repeatCount > 0) event.keyCode in pressed
            else onKeyPress(event.keyCode).also { if (it) pressed.add(event.keyCode) }
        KeyEvent.ACTION_UP -> pressed.remove(event.keyCode)
        else -> false
    }

    protected abstract fun onKeyPress(keyCode: Int): Boolean
}
