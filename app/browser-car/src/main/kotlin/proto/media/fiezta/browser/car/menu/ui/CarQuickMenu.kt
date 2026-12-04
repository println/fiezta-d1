package proto.media.fiezta.browser.car.menu.ui

import android.view.KeyEvent
import android.view.View
import android.view.animation.LinearInterpolator
import proto.media.fiezta.browser.keys.KeyPressHandler
import proto.media.fiezta.browser.car.voice.QuickMenu
import proto.media.fiezta.browser.car.voice.QuickMenuItem
import proto.media.fiezta.browser.car.R

class CarQuickMenu(private val root: View, private val onItemChosen: (QuickMenuItem) -> Unit) : KeyPressHandler() {

    private val menu = QuickMenu()
    private val itemViews = ITEM_VIEW_IDS.map { root.findViewById<View>(it) }
    private val countdown = root.findViewById<View>(R.id.quick_menu_countdown)
    private val closeWhenIdle = Runnable { close() }

    init {
        (countdown.parent as View).clipToOutline = true
        itemViews.forEachIndexed { index, view -> view.setOnClickListener { choose(menu.items[index]) } }
    }

    val isOpen: Boolean
        get() = root.visibility == View.VISIBLE

    fun open() {
        menu.open()
        render()
        root.visibility = View.VISIBLE
        root.bringToFront()
        closeLaterIfIdle()
    }

    fun move(forward: Boolean) {
        menu.move(forward)
        render()
        closeLaterIfIdle()
    }

    fun confirm() = choose(menu.selectedItem)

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

    fun close() {
        root.removeCallbacks(closeWhenIdle)
        countdown.animate().cancel()
        root.visibility = View.GONE
    }

    private fun choose(item: QuickMenuItem) {
        close()
        onItemChosen(item)
    }

    private fun render() {
        itemViews.forEachIndexed { index, view -> view.isActivated = index == menu.selected }
    }

    private fun closeLaterIfIdle() {
        root.removeCallbacks(closeWhenIdle)
        root.postDelayed(closeWhenIdle, IDLE_CLOSE_MILLIS)
        countdown.animate().cancel()
        countdown.post { countdown.pivotX = countdown.width.toFloat() }
        countdown.scaleX = 1f
        countdown.animate().scaleX(0f).setDuration(IDLE_CLOSE_MILLIS).setInterpolator(LinearInterpolator()).start()
    }

    private companion object {
        const val IDLE_CLOSE_MILLIS = 8_000L
        val ITEM_VIEW_IDS = listOf(
            R.id.quick_menu_back, R.id.quick_menu_home, R.id.quick_menu_play_pause, R.id.quick_menu_full_screen
        )
    }
}
