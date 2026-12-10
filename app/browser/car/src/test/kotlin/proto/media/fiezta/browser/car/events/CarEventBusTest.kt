package proto.media.fiezta.browser.car.events

import org.junit.Assert.assertEquals
import org.junit.Test

class CarEventBusTest {

    private val toBrowser = mutableListOf<CarEvent>()
    private var playing = false
    private val bus = CarEventBus({ event, _ -> toBrowser.add(event) }) { playing }

    @Test
    fun withNothingFocusedTheBrowserGetsTheEvent() {
        bus.publish(CarEvent.RIGHT)
        assertEquals(listOf(CarEvent.RIGHT), toBrowser)
    }

    @Test
    fun theLastHandlerTakingFocusGetsEverythingAndNothingReachesTheBrowser() {
        val first = mutableListOf<CarEvent>()
        val second = mutableListOf<CarEvent>()
        bus.take { event, _ -> first.add(event) }
        bus.take { event, _ -> second.add(event) }
        bus.publish(CarEvent.LEFT)
        assertEquals(emptyList<CarEvent>(), first)
        assertEquals(listOf(CarEvent.LEFT), second)
        assertEquals(emptyList<CarEvent>(), toBrowser)
    }

    @Test
    fun releasingFocusGivesTheEventsBackToTheBrowser() {
        val dialog = CarEventHandler { _, _ -> }
        bus.take(dialog)
        bus.release(dialog)
        bus.publish(CarEvent.COMMIT)
        assertEquals(listOf(CarEvent.COMMIT), toBrowser)
    }

    @Test
    fun whilePlayingTheWheelBecomesMediaControls() {
        playing = true
        bus.publish(CarEvent.RIGHT, forward = true)
        bus.publish(CarEvent.LEFT, forward = false)
        bus.publish(CarEvent.COMMIT, forward = true)
        bus.publish(CarEvent.COMMIT, forward = false)
        bus.publish(CarEvent.COMMIT)
        assertEquals(
            listOf(CarEvent.MEDIA_NEXT, CarEvent.MEDIA_PREVIOUS, CarEvent.MEDIA_SEEK_FORWARD, CarEvent.MEDIA_SEEK_BACKWARD, CarEvent.MEDIA_PLAY_PAUSE),
            toBrowser
        )
    }

    @Test
    fun aFocusedDialogNeverGetsMediaEvents() {
        playing = true
        val dialog = mutableListOf<CarEvent>()
        bus.take { event, _ -> dialog.add(event) }
        bus.publish(CarEvent.RIGHT, forward = true)
        assertEquals(listOf(CarEvent.RIGHT), dialog)
    }
}
