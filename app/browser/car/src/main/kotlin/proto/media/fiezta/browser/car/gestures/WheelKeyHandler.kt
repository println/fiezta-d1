package proto.media.fiezta.browser.car.gestures

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import proto.media.fiezta.browser.car.CommandIds
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.CarEventBus
import proto.media.fiezta.browser.keys.KeyHandler

class WheelKeyHandler(private val bus: () -> CarEventBus, private val keyCommandId: () -> String?) : KeyHandler {

    private val handler = Handler(Looper.getMainLooper())
    private val secondPressExpiry: Runnable = Runnable { gestures.onWaitExpired() }
    private var heldSeek: Runnable? = null
    private val gestures: WheelGestures = WheelGestures(object : WheelGestures.Output {
        override fun publish(event: CarEvent, forward: Boolean) = bus().publish(event, forward, commandId())

        override fun waitForSecondPress() {
            handler.postDelayed(secondPressExpiry, SECOND_PRESS_WINDOW_MS)
        }

        override fun cancelWait() = handler.removeCallbacks(secondPressExpiry)

        override fun startHeldSeek(forward: Boolean) {
            stopHeldSeek()
            heldSeek = object : Runnable {
                override fun run() {
                    bus().publishHeldSeek(forward, CommandIds.next())
                    handler.postDelayed(this, HELD_SEEK_INTERVAL_MS)
                }
            }.also { handler.postDelayed(it, HELD_SEEK_INTERVAL_MS) }
        }

        override fun stopHeldSeek() {
            heldSeek?.let(handler::removeCallbacks)
            heldSeek = null
        }
    })
    private var playPauseHeld = false

    override fun handle(event: KeyEvent): Boolean {
        val forward = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> true
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> false
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> return handlePlayPause(event)
            else -> return false
        }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> gestures.onDown(forward, repeated = event.repeatCount > 0)
            KeyEvent.ACTION_UP -> gestures.onUp()
        }
        return true
    }

    private fun handlePlayPause(event: KeyEvent): Boolean {
        when {
            event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 -> playPauseHeld = false
            event.action == KeyEvent.ACTION_DOWN && !playPauseHeld -> {
                playPauseHeld = true
                bus().publish(CarEvent.MEDIA_TOGGLE_FULLSCREEN, commandId = commandId())
            }
            event.action == KeyEvent.ACTION_UP && !playPauseHeld -> bus().publish(CarEvent.COMMIT, commandId = commandId())
        }
        return true
    }

    private fun commandId() = keyCommandId() ?: CommandIds.next()

    private companion object {
        const val SECOND_PRESS_WINDOW_MS = 250L
        const val HELD_SEEK_INTERVAL_MS = 400L
    }
}
