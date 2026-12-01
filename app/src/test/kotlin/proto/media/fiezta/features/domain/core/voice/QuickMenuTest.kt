package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickMenuTest {

    private val menu = QuickMenu()

    @Test
    fun theMenuOffersHomeReloadFullScreenAndBackInThatOrder() {
        assertEquals(
            listOf(QuickMenuItem.HOME, QuickMenuItem.RELOAD, QuickMenuItem.FULL_SCREEN, QuickMenuItem.BACK),
            menu.items
        )
    }

    @Test
    fun itOpensOnTheFirstItem() {
        menu.move(forward = true)
        menu.open()
        assertEquals(QuickMenuItem.HOME, menu.selectedItem)
    }

    @Test
    fun theKeysWalkSidewaysAndWrapAround() {
        menu.move(forward = true)
        assertEquals(QuickMenuItem.RELOAD, menu.selectedItem)
        menu.move(forward = false)
        menu.move(forward = false)
        assertEquals(QuickMenuItem.BACK, menu.selectedItem)
        menu.move(forward = true)
        assertEquals(QuickMenuItem.HOME, menu.selectedItem)
    }

    @Test
    fun backOnlyClosesTheMenu() {
        assertNull(QuickMenuItem.BACK.command)
        assertEquals(VoiceCommand.FULL_SCREEN, QuickMenuItem.FULL_SCREEN.command)
    }
}
