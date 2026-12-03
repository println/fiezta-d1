package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackKeyGestureTest {

    private val calls = mutableListOf<String>()
    private val gesture = TrackKeyGesture(object : TrackKeyGesture.Output {
        override fun skip(forward: Boolean) { calls += if (forward) "next" else "previous" }
        override fun startSeek(forward: Boolean) { calls += if (forward) "seek forward" else "seek back" }
        override fun stopSeek() { calls += "stop seek" }
        override fun tapThenHold(forward: Boolean) { calls += if (forward) "next gesture" else "previous gesture" }
        override fun waitForSecondPress() { calls += "wait" }
        override fun cancelWait() { calls += "cancel wait" }
    })

    private fun tap(forward: Boolean, gestures: Boolean = true) {
        gesture.onDown(forward, held = false, gestures = gestures)
        gesture.onUp()
    }

    private fun hold(forward: Boolean, gestures: Boolean = true) {
        gesture.onDown(forward, held = false, gestures = gestures)
        gesture.onDown(forward, held = true, gestures = gestures)
        gesture.onUp()
    }

    @Test
    fun withoutGesturesATapSkipsAtOnce() {
        tap(forward = true, gestures = false)
        tap(forward = false, gestures = false)
        assertEquals(listOf("next", "previous"), calls)
    }

    @Test
    fun withoutGesturesAHoldSeeks() {
        hold(forward = true, gestures = false)
        assertEquals(listOf("seek forward", "stop seek"), calls)
    }

    @Test
    fun withGesturesATapSkipsOnceTheWaitIsOver() {
        tap(forward = true)
        assertEquals(listOf("wait"), calls)
        gesture.onWaitExpired()
        assertEquals(listOf("wait", "next"), calls)
    }

    @Test
    fun aTapThenAHoldOnTheSameKeyIsAGestureWithoutSkipping() {
        tap(forward = true)
        hold(forward = true)
        gesture.onWaitExpired()
        assertEquals(listOf("wait", "cancel wait", "next gesture"), calls)
    }

    @Test
    fun theGestureWorksOnThePreviousKeyToo() {
        tap(forward = false)
        hold(forward = false)
        assertEquals(listOf("wait", "cancel wait", "previous gesture"), calls)
    }

    @Test
    fun aHoldWithoutATapBeforeItSeeks() {
        hold(forward = true)
        assertEquals(listOf("seek forward", "stop seek"), calls)
    }

    @Test
    fun twoTapsSkipTwice() {
        tap(forward = true)
        tap(forward = true)
        gesture.onWaitExpired()
        assertEquals(listOf("wait", "cancel wait", "next", "wait", "next"), calls)
    }

    @Test
    fun aTapThenAHoldOnTheOtherKeySkipsThenSeeks() {
        tap(forward = true)
        hold(forward = false)
        assertEquals(listOf("wait", "cancel wait", "next", "seek back", "stop seek"), calls)
    }

    @Test
    fun aTapThenAHoldAfterTheWaitSkipsThenSeeks() {
        tap(forward = true)
        gesture.onWaitExpired()
        hold(forward = true)
        assertEquals(listOf("wait", "next", "seek forward", "stop seek"), calls)
    }

    @Test
    fun aReleaseWithoutAPressDoesNothing() {
        gesture.onUp()
        gesture.onWaitExpired()
        assertEquals(emptyList<String>(), calls)
    }
}
