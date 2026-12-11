package proto.media.fiezta.browser.car.toolbar

import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.fullscreen.ui.FullscreenControls
import proto.media.fiezta.browser.car.menu.ui.CarMenuBubble
import proto.media.fiezta.browser.car.projection.DriverSideMirror
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.settings.car.ScreenSide
import proto.media.fiezta.browser.settings.car.ToolbarPosition

class CarToolbarLayout(
    root: View,
    private val fullscreenControls: FullscreenControls,
    private val pageView: () -> View,
    private val isVideoFullscreen: () -> Boolean,
    private val isOverlayScreenOpen: () -> Boolean
) {

    private val context = root.context
    private val resources = root.resources
    private val rootLayout: FrameLayout = root.findViewById(R.id.root_layout)
    private val container: LinearLayout = root.findViewById(R.id.container)
    private val toolbarWrapper: View = root.findViewById(R.id.toolbar_wrapper)
    private val toolbar: LinearLayout = root.findViewById(R.id.toolbar)
    private val webViewSlot: FrameLayout = root.findViewById(R.id.web_view_slot)
    private val favoritesBar: View = root.findViewById(R.id.car_favorites_bar)
    private val settingsPanel: View = root.findViewById(R.id.settings_panel)
    private val menuBubbleView: ImageView = root.findViewById(R.id.menu_bubble)
    private val menuBubble = CarMenuBubble(
        menuBubbleView,
        onTap = { toggle() },
        onMoved = { x, y -> CarBrowserSettings.setCarMenuBubblePosition(context, x, y) }
    )
    val webViewContainer: View = root.findViewById(R.id.webview_container)

    private var position = ToolbarPosition.LEFT
    private var driverSide = ScreenSide.LEFT
    private var autoHideEnabled = CarBrowserSettings.isCarToolbarAutoHide(context)
    private var bookmarksBarEnabled = CarBrowserSettings.isCarBookmarksBarVisible(context)

    var mirroredSide = ScreenSide.LEFT
        private set

    val layoutKey: String
        get() = "${driverSide.name}:${position.name}"

    private val hideWhenIdle = Runnable { if (canAutoHideNow() || isVideoFullscreen()) hide() }

    private val focusChangeListener = View.OnFocusChangeListener { focusedView, hasFocus ->
        if (hasFocus) {
            show()
        } else {
            focusedView.post { if (!toolbar.hasFocus()) scheduleAutoHide() }
        }
    }

    fun start() {
        driverSide = CarBrowserSettings.getCarDriverSide(context)
        mirrorToDriverSide()
        apply(storedPosition())
        if (autoHideEnabled) {
            toolbarWrapper.post { hideImmediately() }
        }
    }

    fun reapply() = apply(position)

    fun obstacles(): List<View> = listOf(toolbarWrapper, menuBubbleView, settingsPanel)

    fun refreshPlacement(root: ViewGroup) {
        val previousPosition = position
        val previousDriverSide = driverSide
        driverSide = CarBrowserSettings.getCarDriverSide(context)
        val newPosition = storedPosition()
        if (newPosition == previousPosition && driverSide == previousDriverSide) return
        CarBrowserSettings.clearCarFullscreenControlsPosition(context)
        TransitionManager.beginDelayedTransition(root, AutoTransition().excludeTarget(menuBubbleView, true))
        mirrorToDriverSide()
        apply(newPosition)
        if (newPosition != previousPosition) {
            showCarToast(root, context.getString(R.string.car_settings_toolbar_position, humanText(newPosition)))
        }
    }

    fun isShown(): Boolean =
        if (position.isVertical) toolbar.translationX == 0f else toolbar.translationY == 0f

    fun canAutoHideNow(): Boolean =
        CarToolbarAutoHide.canHide(autoHideEnabled, isOverlayScreenOpen(), isVideoFullscreen())

    fun show() {
        menuBubble.showMenuOpen()
        toolbar.visibility = View.VISIBLE
        toolbar.removeCallbacks(hideWhenIdle)
        toolbar.animate().cancel()
        if (!isShown()) {
            if (position.isVertical) {
                toolbar.animate().setDuration(SLIDE_MILLIS).translationX(0f)
            } else {
                toolbar.animate().setDuration(SLIDE_MILLIS).translationY(0f)
            }
        }
        scheduleAutoHide()
    }

    fun hide() {
        menuBubble.showMenuClosed()
        toolbar.animate().cancel()
        if (isShown()) {
            val translation = hiddenTranslation()
            if (position.isVertical) {
                toolbar.animate().setDuration(SLIDE_MILLIS).translationX(translation)
            } else {
                toolbar.animate().setDuration(SLIDE_MILLIS).translationY(translation)
            }
        }
    }

    fun showBriefly() {
        toolbar.removeCallbacks(hideWhenIdle)
        show()
        toolbar.postDelayed(hideWhenIdle, PEEK_MILLIS)
    }

    fun holdOpen() {
        toolbar.removeCallbacks(hideWhenIdle)
    }

    fun scheduleAutoHide() {
        toolbar.removeCallbacks(hideWhenIdle)
        if (canAutoHideNow()) {
            toolbar.postDelayed(hideWhenIdle, AUTO_HIDE_IDLE_DELAY_MILLIS)
        }
    }

    fun onFullscreenEntered() {
        hide()
        fullscreenControls.hide(animated = false)
        favoritesBar.visibility = View.GONE
        refreshMenuBubbleVisibility()
    }

    fun onFullscreenExited() {
        show()
        fullscreenControls.hide(animated = false)
        if (bookmarksBarEnabled) favoritesBar.visibility = View.VISIBLE
        refreshMenuBubbleVisibility()
    }

    fun setBookmarksBarEnabled(enabled: Boolean) {
        if (bookmarksBarEnabled == enabled) return
        bookmarksBarEnabled = enabled
        apply(position)
    }

    fun setAutoHideEnabled(enabled: Boolean) {
        if (autoHideEnabled == enabled) return
        autoHideEnabled = enabled
        apply(position)
        if (enabled) {
            toolbarWrapper.post { hideImmediately() }
        } else {
            show()
        }
    }

    private fun storedPosition(): ToolbarPosition =
        ToolbarPosition.parse(CarBrowserSettings.getCarToolbarPosition(context), driverSide)

    private fun mirrorToDriverSide() {
        if (mirroredSide == driverSide) return
        DriverSideMirror.flip(rootLayout)
        mirroredSide = driverSide
    }

    private fun toggle() {
        if (isShown()) hide() else show()
    }

    private fun hiddenTranslation(): Float {
        if (position.isVertical) {
            val width = toolbar.measuredWidth
            return (if (position == ToolbarPosition.LEFT) -width else width).toFloat()
        }
        val height = toolbar.measuredHeight
        return (if (position == ToolbarPosition.TOP) -height else height).toFloat()
    }

    private fun hideImmediately() {
        menuBubble.showMenuClosed()
        toolbar.animate().cancel()
        toolbar.removeCallbacks(hideWhenIdle)
        val translation = hiddenTranslation()
        if (position.isVertical) toolbar.translationX = translation else toolbar.translationY = translation
    }

    private fun refreshMenuBubbleVisibility() {
        if (autoHideEnabled && !isVideoFullscreen()) menuBubble.show() else menuBubble.hide()
    }

    private fun apply(newPosition: ToolbarPosition) {
        val wasShown = isShown()
        position = newPosition
        val vertical = newPosition.isVertical

        container.orientation = if (vertical) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        toolbar.orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

        val thickness = resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val match = LinearLayout.LayoutParams.MATCH_PARENT

        toolbarWrapper.layoutParams = if (vertical) {
            LinearLayout.LayoutParams(thickness, match, 0f)
        } else {
            LinearLayout.LayoutParams(match, thickness, 0f)
        }

        webViewContainer.layoutParams = if (vertical) {
            LinearLayout.LayoutParams(0, match, 1f)
        } else {
            LinearLayout.LayoutParams(match, 0, 1f)
        }

        detachToolbarWrapper()
        container.addView(toolbarWrapper, if (newPosition.barFirst) 0 else container.childCount)

        val order = if (!vertical && driverSide == ScreenSide.RIGHT) BUTTON_ORDER.reversedArray() else BUTTON_ORDER
        val buttons = order.map { toolbar.findViewById<View>(it) }
        positionSettingsPanel(thickness)
        toolbar.layoutParams = FrameLayout.LayoutParams(match, match)
        toolbar.removeAllViews()
        for (button in buttons) {
            button.layoutParams = if (vertical) {
                LinearLayout.LayoutParams(thickness, 0, 1f)
            } else {
                LinearLayout.LayoutParams(thickness, thickness, 0f).apply {
                    val halfSpacing = resources.getDimensionPixelSize(R.dimen.car_toolbar_button_spacing) / 2
                    setMargins(halfSpacing, 0, halfSpacing, 0)
                }
            }
            toolbar.addView(button)
        }

        assignFocusOrder(order, newPosition)
        cancelHideAnimation()
        placeFullscreenControls(thickness)
        applyAutoHideOverlay(wasShown)
        positionFavoritesBar(newPosition)
    }

    private fun favoritesBarOnLeft(position: ToolbarPosition): Boolean =
        position.favoritesBarSide(driverSide) == ScreenSide.LEFT

    private fun favoritesBarWidth(): Int =
        if (bookmarksBarEnabled) resources.getDimensionPixelSize(R.dimen.car_favorites_bar_width) else 0

    private fun positionFavoritesBar(position: ToolbarPosition) {
        val onLeft = favoritesBarOnLeft(position)
        val width = favoritesBarWidth()
        favoritesBar.visibility = if (bookmarksBarEnabled && !isVideoFullscreen()) View.VISIBLE else View.GONE
        favoritesBar.layoutParams = (favoritesBar.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = if (onLeft) Gravity.START else Gravity.END
        }
        webViewSlot.layoutParams = (webViewSlot.layoutParams as FrameLayout.LayoutParams).apply {
            leftMargin = if (onLeft) width else 0
            rightMargin = if (onLeft) 0 else width
        }
    }

    private fun detachToolbarWrapper() {
        (toolbarWrapper.parent as? ViewGroup)?.removeView(toolbarWrapper)
    }

    private fun gravity(): Int = when (position) {
        ToolbarPosition.LEFT -> Gravity.START or Gravity.CENTER_VERTICAL
        ToolbarPosition.RIGHT -> Gravity.END or Gravity.CENTER_VERTICAL
        ToolbarPosition.TOP -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ToolbarPosition.BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    }

    private fun applyAutoHideOverlay(wasShown: Boolean) {
        if (!autoHideEnabled) {
            menuBubble.hide()
            return
        }
        detachToolbarWrapper()
        rootLayout.addView(toolbarWrapper, rootLayout.indexOfChild(menuBubbleView) + 1)

        val vertical = position.isVertical
        val thickness = resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val match = FrameLayout.LayoutParams.MATCH_PARENT
        toolbarWrapper.layoutParams = FrameLayout.LayoutParams(
            if (vertical) thickness else match,
            if (vertical) match else thickness
        ).apply { gravity = gravity() }

        webViewContainer.layoutParams =
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)

        positionMenuBubble()
        refreshMenuBubbleVisibility()
        if (!wasShown) {
            toolbarWrapper.post { hideImmediately() }
        }
    }

    private fun positionMenuBubble() {
        val margin = resources.getDimensionPixelSize(R.dimen.car_menu_bubble_margin)
        val clearOfToolbar = margin + resources.getDimensionPixelSize(R.dimen.car_toolbar_thickness)
        val leftExtra = if (favoritesBarOnLeft(position)) favoritesBarWidth() else 0
        val rightExtra = if (favoritesBarOnLeft(position)) 0 else favoritesBarWidth()
        menuBubbleView.layoutParams = (menuBubbleView.layoutParams as FrameLayout.LayoutParams).apply {
            gravity = gravity()
            setMargins(
                (if (position == ToolbarPosition.LEFT) clearOfToolbar else margin) + leftExtra,
                if (position == ToolbarPosition.TOP) clearOfToolbar else margin,
                (if (position == ToolbarPosition.RIGHT) clearOfToolbar else margin) + rightExtra,
                if (position == ToolbarPosition.BOTTOM) clearOfToolbar else margin
            )
        }
        menuBubbleView.translationX = 0f
        menuBubbleView.translationY = 0f
        val appContext = context.applicationContext
        CarBrowserSettings.getCarMenuBubblePosition(appContext)?.let { (x, y) ->
            menuBubble.placeAt(x, y) { CarBrowserSettings.clearCarMenuBubblePosition(appContext) }
        }
    }

    private fun assignFocusOrder(order: IntArray, position: ToolbarPosition) {
        val vertical = position.isVertical
        for (i in order.indices) {
            val button = toolbar.findViewById<View>(order[i])
            button.onFocusChangeListener = focusChangeListener
            button.nextFocusUpId = View.NO_ID
            button.nextFocusDownId = View.NO_ID
            button.nextFocusLeftId = View.NO_ID
            button.nextFocusRightId = View.NO_ID

            val previous = order[if (i == 0) 0 else i - 1]
            val next = order[if (i == order.size - 1) i else i + 1]
            if (vertical) {
                button.nextFocusUpId = previous
                button.nextFocusDownId = next
                if (position == ToolbarPosition.LEFT) {
                    button.nextFocusRightId = R.id.web_view
                } else {
                    button.nextFocusLeftId = R.id.web_view
                }
            } else {
                button.nextFocusLeftId = previous
                button.nextFocusRightId = next
                if (position == ToolbarPosition.TOP) {
                    button.nextFocusDownId = R.id.web_view
                } else {
                    button.nextFocusUpId = R.id.web_view
                }
            }
        }

        val page = pageView()
        page.nextFocusUpId = View.NO_ID
        page.nextFocusDownId = View.NO_ID
        page.nextFocusLeftId = View.NO_ID
        page.nextFocusRightId = View.NO_ID

        val firstButton = order[0]
        if (vertical) {
            if (position == ToolbarPosition.LEFT) {
                page.nextFocusLeftId = firstButton
            } else {
                page.nextFocusRightId = firstButton
            }
        } else {
            if (position == ToolbarPosition.TOP) {
                page.nextFocusUpId = firstButton
            } else {
                page.nextFocusDownId = firstButton
            }
        }
    }

    private fun cancelHideAnimation() {
        menuBubble.showMenuOpen()
        toolbar.removeCallbacks(hideWhenIdle)
        toolbar.animate().cancel()
        toolbar.translationX = 0f
        toolbar.translationY = 0f
        toolbar.visibility = View.VISIBLE
    }

    private fun positionSettingsPanel(toolbarThickness: Int) {
        val params = settingsPanel.layoutParams as FrameLayout.LayoutParams
        val margin = resources.getDimensionPixelSize(R.dimen.car_settings_panel_margin)
        params.setMargins(margin, margin, margin, margin)
        val reservedByToolbar = if (autoHideEnabled) 0 else toolbarThickness
        params.gravity = if (position.settingsPanelSide(driverSide) == ScreenSide.LEFT) Gravity.START else Gravity.END
        when (position) {
            ToolbarPosition.LEFT -> params.leftMargin += reservedByToolbar
            ToolbarPosition.RIGHT -> params.rightMargin += reservedByToolbar
            ToolbarPosition.TOP -> params.topMargin += reservedByToolbar
            ToolbarPosition.BOTTOM -> params.bottomMargin += reservedByToolbar
        }
        if (favoritesBarOnLeft(position)) {
            params.leftMargin += favoritesBarWidth()
        } else {
            params.rightMargin += favoritesBarWidth()
        }
        settingsPanel.layoutParams = params
    }

    private fun placeFullscreenControls(toolbarThickness: Int) {
        val reserved = if (autoHideEnabled) 0 else toolbarThickness
        fullscreenControls.place(
            defaultOnLeft = position.settingsPanelSide(driverSide) == ScreenSide.LEFT,
            reservedLeft = if (position == ToolbarPosition.LEFT) reserved else 0,
            reservedTop = if (position == ToolbarPosition.TOP) reserved else 0,
            reservedRight = if (position == ToolbarPosition.RIGHT) reserved else 0
        )
    }

    private fun humanText(position: ToolbarPosition): String = context.getString(
        when (position) {
            ToolbarPosition.TOP -> R.string.car_toolbar_position_top
            ToolbarPosition.LEFT -> R.string.car_toolbar_position_left
            ToolbarPosition.RIGHT -> R.string.car_toolbar_position_right
            ToolbarPosition.BOTTOM -> R.string.car_toolbar_position_bottom
        }
    )

    private companion object {
        const val SLIDE_MILLIS = 200L
        const val PEEK_MILLIS = 3000L
        const val AUTO_HIDE_IDLE_DELAY_MILLIS = 5000L

        val BUTTON_ORDER = intArrayOf(
            R.id.home_button,
            R.id.refresh_button,
            R.id.back_button,
            R.id.voice_button,
            R.id.settings_button
        )
    }
}
