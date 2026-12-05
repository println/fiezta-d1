package proto.media.fiezta.browser.car.gestures

import org.junit.Assert.assertEquals
import org.junit.Test

class WheelGesturesTest {

    private val commands = mutableListOf<WheelCommand>()
    private val gestures = WheelGestures(object : WheelGestures.Output {
        override fun command(command: WheelCommand) {
            commands.add(command)
        }

        override fun waitForSecondPress() = Unit

        override fun cancelWait() = Unit
    })

    private fun tap(forward: Boolean) {
        gestures.onDown(forward, repeated = false)
        gestures.onUp()
    }

    private fun hold(forward: Boolean) {
        gestures.onDown(forward, repeated = false)
        gestures.onDown(forward, repeated = true)
        gestures.onUp()
    }

    @Test
    fun `a tap moves once the second press window expires`() {
        tap(forward = true)
        assertEquals(emptyList<WheelCommand>(), commands)
        gestures.onWaitExpired()
        assertEquals(listOf(WheelCommand.RIGHT), commands)
    }

    @Test
    fun `a hold commits without waiting for the release`() {
        gestures.onDown(forward = false, repeated = false)
        gestures.onDown(forward = false, repeated = true)
        assertEquals(listOf(WheelCommand.COMMIT), commands)
    }

    @Test
    fun `tap then hold is a shortcut and does not move`() {
        tap(forward = true)
        hold(forward = true)
        gestures.onWaitExpired()
        assertEquals(listOf(WheelCommand.SHORTCUT1), commands)
    }

    @Test
    fun `two quick taps are two moves`() {
        tap(forward = true)
        tap(forward = true)
        gestures.onWaitExpired()
        assertEquals(listOf(WheelCommand.RIGHT, WheelCommand.RIGHT), commands)
    }

    @Test
    fun `pressing the other key moves for the pending tap first`() {
        tap(forward = true)
        hold(forward = false)
        assertEquals(listOf(WheelCommand.RIGHT, WheelCommand.COMMIT), commands)
    }
}
