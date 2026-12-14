package proto.media.fiezta.browser.car.menu.ui

import android.view.KeyEvent
import android.view.View
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.CarEventBus
import proto.media.fiezta.browser.car.voice.QuickMenu
import proto.media.fiezta.browser.car.voice.QuickMenuItem
import proto.media.fiezta.browser.keys.KeyPressHandler
import timber.log.Timber

class CarQuickMenu(
    private val dialog: CarDialog,
    events: CarEventBus,
    private val onItemChosen: (QuickMenuItem) -> Unit
) : KeyPressHandler() {

    private val menu = QuickMenu()
    private val itemViews = ITEM_VIEW_IDS.map { dialog.findViewById<View>(it) }

    init {
        dialog.events = events
        dialog.onEvent = ::handle
        itemViews.forEachIndexed { index, view -> view.setOnClickListener { choose(menu.items[index]) } }
    }

    val isOpen: Boolean
        get() = dialog.isOpen

    fun open() {
        Timber.tag(TAG).d("quick menu opened")
        menu.open()
        render()
        dialog.show()
        dialog.restartDeadline()
    }

    fun move(forward: Boolean) {
        menu.move(forward)
        Timber.tag(TAG).d("quick menu selected ${menu.selectedItem}")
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

    private fun handle(event: CarEvent) {
        when (event) {
            CarEvent.LEFT -> move(forward = false)
            CarEvent.RIGHT -> move(forward = true)
            CarEvent.COMMIT -> confirm()
            else -> Unit
        }
    }

    private fun choose(item: QuickMenuItem) {
        Timber.tag(TAG).d("quick menu chose $item")
        close()
        onItemChosen(item)
    }

    private fun render() {
        itemViews.forEachIndexed { index, view -> view.isActivated = index == menu.selected }
    }

    private companion object {
        const val TAG = "CarQuickMenu"
        val ITEM_VIEW_IDS = listOf(
            R.id.quick_menu_back, R.id.quick_menu_home, R.id.quick_menu_play_pause, R.id.quick_menu_full_screen,
            R.id.quick_menu_settings
        )
    }
}
