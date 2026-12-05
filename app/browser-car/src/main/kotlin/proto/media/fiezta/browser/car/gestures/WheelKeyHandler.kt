package proto.media.fiezta.browser.car.gestures

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import proto.media.fiezta.browser.keys.KeyHandler

class WheelKeyHandler(private val onCommand: (WheelCommand) -> Unit) : KeyHandler {

    private val handler = Handler(Looper.getMainLooper())
    private val secondPressExpiry: Runnable = Runnable { gestures.onWaitExpired() }
    private val gestures: WheelGestures = WheelGestures(object : WheelGestures.Output {
        override fun command(command: WheelCommand) = onCommand(command)

        override fun waitForSecondPress() {
            handler.postDelayed(secondPressExpiry, SECOND_PRESS_WINDOW_MS)
        }

        override fun cancelWait() = handler.removeCallbacks(secondPressExpiry)
    })

    override fun handle(event: KeyEvent): Boolean {
        val forward = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> true
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> false
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onCommand(WheelCommand.COMMIT)
                return true
            }
            else -> return false
        }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> gestures.onDown(forward, repeated = event.repeatCount > 0)
            KeyEvent.ACTION_UP -> gestures.onUp()
        }
        return true
    }

    private companion object {
        const val SECOND_PRESS_WINDOW_MS = 250L
    }
}
