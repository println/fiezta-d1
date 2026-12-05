package proto.media.fiezta.browser.car.gestures

import org.junit.Assert.assertEquals
import org.junit.Test

class WheelFocusTest {

    private val received = mutableListOf<String>()
    private fun recorder(name: String) = WheelCommandHandler { received.add("$name $it") }

    private val browser = recorder("browser")
    private val menu = recorder("menu")
    private val voice = recorder("voice")
    private val focus = WheelFocus(browser)

    @Test
    fun `the browser gets commands when nothing has focus`() {
        focus.dispatch(WheelCommand.LEFT)
        assertEquals(listOf("browser LEFT"), received)
    }

    @Test
    fun `the focused handler gets every command and nothing leaks behind it`() {
        focus.take(menu)
        focus.dispatch(WheelCommand.RIGHT)
        focus.dispatch(WheelCommand.SHORTCUT2)
        assertEquals(listOf("menu RIGHT", "menu SHORTCUT2"), received)
    }

    @Test
    fun `releasing the top gives focus back to the one below`() {
        focus.take(menu)
        focus.take(voice)
        focus.dispatch(WheelCommand.COMMIT)
        focus.release(voice)
        focus.dispatch(WheelCommand.COMMIT)
        focus.release(menu)
        focus.dispatch(WheelCommand.COMMIT)
        assertEquals(listOf("voice COMMIT", "menu COMMIT", "browser COMMIT"), received)
    }

    @Test
    fun `releasing out of order keeps the top focused`() {
        focus.take(menu)
        focus.take(voice)
        focus.release(menu)
        focus.dispatch(WheelCommand.LEFT)
        assertEquals(listOf("voice LEFT"), received)
    }
}
