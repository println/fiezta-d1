package proto.media.fiezta.browser.car.gestures

import proto.media.fiezta.browser.car.events.CarEvent

class WheelGestures(private val output: Output) {

    interface Output {
        fun publish(event: CarEvent, forward: Boolean)
        fun waitForSecondPress()
        fun cancelWait()
        fun startHeldSeek(forward: Boolean)
        fun stopHeldSeek()
    }

    private class Press(val forward: Boolean, val second: Boolean) {
        var held = false
    }

    private var press: Press? = null
    private var pendingTap: Boolean? = null

    fun onDown(forward: Boolean, repeated: Boolean) {
        if (repeated) onHeld() else onPressed(forward)
    }

    fun onUp() {
        output.stopHeldSeek()
        val released = press ?: return
        press = null
        if (released.held) return
        if (released.second) {
            pendingTap = null
            output.publish(CarEvent.move(released.forward), released.forward)
            output.publish(CarEvent.move(released.forward), released.forward)
        } else {
            pendingTap = released.forward
            output.waitForSecondPress()
        }
    }

    fun onWaitExpired() {
        val forward = pendingTap ?: return
        pendingTap = null
        output.publish(CarEvent.move(forward), forward)
    }

    private fun onPressed(forward: Boolean) {
        output.cancelWait()
        val pending = pendingTap
        if (pending != null && pending != forward) {
            pendingTap = null
            output.publish(CarEvent.move(pending), pending)
        }
        press = Press(forward, second = pendingTap == forward)
    }

    private fun onHeld() {
        val held = press ?: return
        if (held.held) return
        held.held = true
        if (held.second) {
            pendingTap = null
            output.publish(CarEvent.shortcut(held.forward), held.forward)
        } else {
            output.publish(CarEvent.COMMIT, held.forward)
            output.startHeldSeek(held.forward)
        }
    }
}
