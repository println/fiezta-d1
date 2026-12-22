package proto.media.hyflex.androidauto

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.hyflex.androidauto.CarHostEffect.HOST_IN_BACKGROUND_WINDOW
import proto.media.hyflex.androidauto.CarHostEffect.NONE
import proto.media.hyflex.androidauto.CarHostEffect.RELEASE_BACKGROUND_WINDOW
import proto.media.hyflex.androidauto.CarHostEvent.ATTACHED_TO_SCREEN
import proto.media.hyflex.androidauto.CarHostEvent.LEFT_WITHOUT_SCREEN
import proto.media.hyflex.androidauto.CarHostEvent.VIEW_DESTROYED
import proto.media.hyflex.androidauto.CarHostState.IN_BACKGROUND_WINDOW
import proto.media.hyflex.androidauto.CarHostState.NO_VIEW
import proto.media.hyflex.androidauto.CarHostState.ON_SCREEN

class CarHostMachineTest {

    private fun run(vararg events: CarHostEvent): List<CarHostTransition> {
        var state = NO_VIEW
        return events.map { event -> CarHostMachine.next(state, event).also { state = it.state } }
    }

    @Test
    fun coldStartWithoutScreenGoesStraightToTheBackgroundWindow() {
        assertEquals(listOf(CarHostTransition(IN_BACKGROUND_WINDOW, HOST_IN_BACKGROUND_WINDOW)), run(LEFT_WITHOUT_SCREEN))
    }

    @Test
    fun openingTheScreenMovesTheSameViewWithoutRecreating() {
        val last = run(LEFT_WITHOUT_SCREEN, ATTACHED_TO_SCREEN).last()
        assertEquals(CarHostTransition(ON_SCREEN, NONE), last)
    }

    @Test
    fun losingTheScreenWhilePlayingFallsBackToTheBackgroundWindow() {
        val last = run(ATTACHED_TO_SCREEN, LEFT_WITHOUT_SCREEN).last()
        assertEquals(CarHostTransition(IN_BACKGROUND_WINDOW, HOST_IN_BACKGROUND_WINDOW), last)
    }

    @Test
    fun aWarmViewStaysInTheBackgroundWindowAcrossScreenRoundTrips() {
        val states = run(ATTACHED_TO_SCREEN, LEFT_WITHOUT_SCREEN, ATTACHED_TO_SCREEN, LEFT_WITHOUT_SCREEN).map { it.state }
        assertEquals(listOf(ON_SCREEN, IN_BACKGROUND_WINDOW, ON_SCREEN, IN_BACKGROUND_WINDOW), states)
    }

    @Test
    fun destroyingTheViewReleasesTheBackgroundWindow() {
        assertEquals(CarHostTransition(NO_VIEW, RELEASE_BACKGROUND_WINDOW), run(LEFT_WITHOUT_SCREEN, VIEW_DESTROYED).last())
        assertEquals(CarHostTransition(NO_VIEW, RELEASE_BACKGROUND_WINDOW), run(ATTACHED_TO_SCREEN, VIEW_DESTROYED).last())
    }

    @Test
    fun destroyingWithoutAViewHasNothingToRelease() {
        assertEquals(CarHostTransition(NO_VIEW, NONE), run(VIEW_DESTROYED).last())
    }

    @Test
    fun aRecreatedViewAfterTheRendererDiesIsHostedAgain() {
        val last = run(LEFT_WITHOUT_SCREEN, VIEW_DESTROYED, LEFT_WITHOUT_SCREEN).last()
        assertEquals(CarHostTransition(IN_BACKGROUND_WINDOW, HOST_IN_BACKGROUND_WINDOW), last)
    }

    @Test
    fun aLiveViewIsNeverLeftWithoutAWindow() {
        val events = CarHostEvent.values()
        for (state in CarHostState.values()) {
            for (event in events) {
                val next = CarHostMachine.next(state, event)
                if (next.state == IN_BACKGROUND_WINDOW) assertEquals(HOST_IN_BACKGROUND_WINDOW, next.effect)
                if (next.state == NO_VIEW) assertEquals(event, VIEW_DESTROYED)
            }
        }
    }
}
