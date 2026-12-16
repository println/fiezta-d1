package proto.media.fiezta.browser.car.gestures

import proto.media.fiezta.browser.car.events.CarEvent

import org.junit.Assert.assertEquals
import org.junit.Test

class WheelGesturesTest {

    private val commands = mutableListOf<CarEvent>()
    private val gestures = WheelGestures(object : WheelGestures.Output {
        override fun publish(event: CarEvent, forward: Boolean) {
            commands.add(event)
        }

        override fun waitForSecondPress() = Unit

        override fun cancelWait() = Unit

        override fun startHeldSeek(forward: Boolean) {
            heldSeeks.add(forward)
        }

        override fun stopHeldSeek() {
            heldSeekStops++
        }
    })
    private val heldSeeks = mutableListOf<Boolean>()
    private var heldSeekStops = 0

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
        assertEquals(emptyList<CarEvent>(), commands)
        gestures.onWaitExpired()
        assertEquals(listOf(CarEvent.RIGHT), commands)
    }

    @Test
    fun `a hold commits without waiting for the release`() {
        gestures.onDown(forward = false, repeated = false)
        gestures.onDown(forward = false, repeated = true)
        assertEquals(listOf(CarEvent.COMMIT), commands)
    }

    @Test
    fun `tap then hold is a shortcut and does not move`() {
        tap(forward = true)
        hold(forward = true)
        gestures.onWaitExpired()
        assertEquals(listOf(CarEvent.SHORTCUT1), commands)
    }

    @Test
    fun `two quick taps are two moves`() {
        tap(forward = true)
        tap(forward = true)
        gestures.onWaitExpired()
        assertEquals(listOf(CarEvent.RIGHT, CarEvent.RIGHT), commands)
    }

    @Test
    fun `pressing the other key moves for the pending tap first`() {
        tap(forward = true)
        hold(forward = false)
        assertEquals(listOf(CarEvent.RIGHT, CarEvent.COMMIT), commands)
    }

    @Test
    fun `a hold starts the held seek and the release stops it`() {
        hold(forward = true)
        assertEquals(listOf(true), heldSeeks)
        assertEquals(1, heldSeekStops)
    }

    @Test
    fun `a hold on the second press is a shortcut and does not seek`() {
        tap(forward = false)
        hold(forward = false)
        assertEquals(emptyList<Boolean>(), heldSeeks)
    }
}
