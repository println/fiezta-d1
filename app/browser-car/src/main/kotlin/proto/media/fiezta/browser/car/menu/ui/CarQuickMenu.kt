package proto.media.fiezta.browser.car.menu.ui

import android.view.KeyEvent
import android.view.View
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.gestures.WheelCommand
import proto.media.fiezta.browser.car.gestures.WheelFocus
import proto.media.fiezta.browser.car.voice.QuickMenu
import proto.media.fiezta.browser.car.voice.QuickMenuItem
import proto.media.fiezta.browser.keys.KeyPressHandler

class CarQuickMenu(
    private val dialog: CarDialog,
    wheelFocus: WheelFocus,
    private val onItemChosen: (QuickMenuItem) -> Unit
) : KeyPressHandler() {

    private val menu = QuickMenu()
    private val itemViews = ITEM_VIEW_IDS.map { dialog.findViewById<View>(it) }

    init {
        dialog.wheelFocus = wheelFocus
        dialog.onCommand = ::handle
        itemViews.forEachIndexed { index, view -> view.setOnClickListener { choose(menu.items[index]) } }
    }

    val isOpen: Boolean
        get() = dialog.isOpen

    fun open() {
        menu.open()
        render()
        dialog.show()
        dialog.restartDeadline()
    }

    fun move(forward: Boolean) {
        menu.move(forward)
        render()
        dialog.restartDeadline()
    }

    fun confirm() = choose(menu.selectedItem)

    fun close() = dialog.hide()

    override fun onKeyPress(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            open()
            return true
        }
        if (!isOpen) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> move(forward = true)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> move(forward = false)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> confirm()
            else -> return false
        }
        return true
    }

    private fun handle(command: WheelCommand) {
        when (command) {
            WheelCommand.LEFT -> move(forward = false)
            WheelCommand.RIGHT -> move(forward = true)
            WheelCommand.COMMIT -> confirm()
            WheelCommand.SHORTCUT1, WheelCommand.SHORTCUT2 -> Unit
        }
    }

    private fun choose(item: QuickMenuItem) {
        close()
        onItemChosen(item)
    }

    private fun render() {
        itemViews.forEachIndexed { index, view -> view.isActivated = index == menu.selected }
    }

    private companion object {
        val ITEM_VIEW_IDS = listOf(
            R.id.quick_menu_back, R.id.quick_menu_home, R.id.quick_menu_play_pause, R.id.quick_menu_full_screen
        )
    }
}
