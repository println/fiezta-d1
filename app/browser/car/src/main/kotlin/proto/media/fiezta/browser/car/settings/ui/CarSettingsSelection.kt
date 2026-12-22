package proto.media.fiezta.browser.car.settings.ui

import android.annotation.SuppressLint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import timber.log.Timber

class CarSettingsSelection(root: ViewGroup, last: View) {

    private val tiles: List<View> = tilesIn(root) + last
    private var index = 0
    private var shown = false

    init {
        tiles.forEach(::selectOnTouch)
    }

    fun reset() {
        shown = false
        select(0)
    }

    fun move(forward: Boolean) {
        if (!shown) return show()
        val step = if (forward) 1 else -1
        var candidate = index
        do {
            candidate = (candidate + step).mod(tiles.size)
        } while (!tiles[candidate].isShown && candidate != index)
        select(candidate)
    }

    fun press() {
        if (!shown) return show()
        val tile = tiles[index]
        Timber.tag(TAG).d("wheel pressed ${tile.resources.getResourceEntryName(tile.id)}")
        tile.performClick()
    }

    private fun show() {
        shown = true
        select(index)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun selectOnTouch(tile: View) {
        tile.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) select(tiles.indexOf(tile))
            false
        }
    }

    private fun select(position: Int) {
        tiles[index].isSelected = false
        index = position
        val tile = tiles[index]
        tile.isSelected = shown
        tile.requestRectangleOnScreen(Rect(0, 0, tile.width, tile.height), false)
        Timber.tag(TAG).d("selected ${tile.resources.getResourceEntryName(tile.id)}")
    }

    private fun tilesIn(group: ViewGroup): List<View> = (0 until group.childCount).map(group::getChildAt).flatMap {
        when (it) {
            is CarSettingsTile -> listOf(it)
            is ViewGroup -> tilesIn(it)
            else -> emptyList()
        }
    }

    private companion object {
        const val TAG = "CarSettingsSelection"
    }
}
