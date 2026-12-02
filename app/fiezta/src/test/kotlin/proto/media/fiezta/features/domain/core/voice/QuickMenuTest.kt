package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickMenuTest {

    private val menu = QuickMenu()

    @Test
    fun theMenuOffersBackHomePlayPauseAndFullScreenInThatOrder() {
        assertEquals(
            listOf(QuickMenuItem.BACK, QuickMenuItem.HOME, QuickMenuItem.PLAY_PAUSE, QuickMenuItem.FULL_SCREEN),
            menu.items
        )
    }

    @Test
    fun itOpensOnTheFirstItem() {
        menu.move(forward = true)
        menu.open()
        assertEquals(QuickMenuItem.BACK, menu.selectedItem)
    }

    @Test
    fun theKeysWalkSidewaysAndWrapAround() {
        menu.move(forward = true)
        assertEquals(QuickMenuItem.HOME, menu.selectedItem)
        menu.move(forward = false)
        menu.move(forward = false)
        assertEquals(QuickMenuItem.FULL_SCREEN, menu.selectedItem)
        menu.move(forward = true)
        assertEquals(QuickMenuItem.BACK, menu.selectedItem)
    }

    @Test
    fun eachItemRunsItsCommand() {
        assertEquals(VoiceCommand.BACK, QuickMenuItem.BACK.command)
        assertEquals(VoiceCommand.FULL_SCREEN, QuickMenuItem.FULL_SCREEN.command)
        assertEquals(VoiceCommand.PLAY_PAUSE, QuickMenuItem.PLAY_PAUSE.command)
    }
}
