package proto.media.fiezta.browser.car.fullscreen.ui

import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.RadioGroup
import android.widget.TextView
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.fullscreen.AspectRatio
import proto.media.fiezta.browser.car.fullscreen.FullscreenControlsPlacement
import proto.media.fiezta.browser.car.fullscreen.FullscreenControlsPlacement.Box
import proto.media.fiezta.browser.car.menu.CarMenuBubblePlacement
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.hyflex.MediaPosition
import timber.log.Timber

class FullscreenControls(private val view: View, private val host: Host) {

    interface Host {
        val isVideoFullscreen: Boolean
        val layoutKey: String
        fun videoArea(): Box?
        fun obstacles(): List<Box>
        fun onExit()
        fun onAutoFullscreenChanged(enabled: Boolean)
        fun onFullscreenModeChanged(native: Boolean)
        fun onCoverPositionChanged(position: Int)
        fun onAspectRatioSelected(aspectRatio: AspectRatio)
        fun onInteraction()
        fun onDragStarted()
        fun onDragFinished()
    }

    private val context = view.context
    private val autoButton: CheckBox = view.findViewById(R.id.auto_fullscreen_button)
    private val aspectRatioGroup: RadioGroup = view.findViewById(R.id.aspect_ratio_group)
    private val bar: View = view.findViewById(R.id.fullscreen_controls_bar)
    private val strip: ViewGroup = view.findViewById(R.id.fullscreen_controls_strip)
    private val pluginOption: CheckBox = view.findViewById(R.id.auto_mode_plugin)
    private val nativeOption: CheckBox = view.findViewById(R.id.auto_mode_native)
    private val autoBackground = autoButton.background
    private val nativeAutoBackground = context.getDrawable(R.drawable.car_fullscreen_menu_option_native_background)
    private var coverPosition = 0
    private var stripShift = 0
    private val hideRunnable = Runnable { hide(animated = true) }
    private var dragging = false
    private var dragDownRawX = 0f
    private var dragDownRawY = 0f
    private var dragStartLeft = 0f
    private var dragStartTop = 0f

    val isInPlace: Boolean
        get() = view.translationX == 0f && view.translationY == 0f

    init {
        ASPECT_RATIO_OPTIONS.forEach { (optionId, aspectRatio) ->
            onTap(optionId) {
                host.onAspectRatioSelected(aspectRatio)
                if (aspectRatio == AspectRatio.COVER) showStrip(optionId, COVER_OPTIONS) else hideStrip()
            }
        }
        onTap(R.id.exit_fullscreen_button) { host.onExit() }
        onTap(R.id.auto_fullscreen_button) {
            host.onAutoFullscreenChanged(autoButton.isChecked)
            if (autoButton.isChecked) showStrip(R.id.auto_fullscreen_button, AUTO_OPTIONS) else hideStrip()
        }
        onTap(R.id.auto_mode_plugin) { chooseFullscreenMode(native = false) }
        onTap(R.id.auto_mode_native) { chooseFullscreenMode(native = true) }
        onTap(R.id.cover_position_up) { moveCover(COVER_STEP) }
        onTap(R.id.cover_position_down) { moveCover(-COVER_STEP) }
        (ASPECT_RATIO_OPTIONS.map { it.first } + R.id.exit_fullscreen_button + R.id.auto_fullscreen_button + AUTO_OPTIONS).forEach {
            enlargeTopIcon(view.findViewById(it))
        }
        view.findViewById<View>(R.id.fullscreen_controls_handle).setOnTouchListener { _, event -> onHandleTouch(event) }
    }

    fun check(aspectRatio: AspectRatio) {
        aspectRatioGroup.check(ASPECT_RATIO_OPTIONS.first { it.second == aspectRatio }.first)
    }

    fun setAutoFullscreenChecked(checked: Boolean) {
        autoButton.isChecked = checked
    }

    fun setNativeFullscreen(native: Boolean) {
        pluginOption.isChecked = !native
        nativeOption.isChecked = native
        autoButton.background = if (native) nativeAutoBackground else autoBackground
    }

    fun setCoverPosition(position: Int) {
        coverPosition = MediaPosition.clamp(position)
    }

    fun show() {
        if (!host.isVideoFullscreen) return
        view.visibility = View.VISIBLE
        view.removeCallbacks(hideRunnable)
        view.clearAnimation()
        if (!isInPlace) view.animate().setDuration(ANIMATION_MILLIS).translationX(0f).translationY(0f)
    }

    fun showBriefly() {
        view.removeCallbacks(hideRunnable)
        show()
        view.postDelayed(hideRunnable, AUTO_HIDE_DELAY_MILLIS)
    }

    fun hide(animated: Boolean) {
        hideStrip()
        view.clearFocus()
        if (!host.isVideoFullscreen) {
            view.animate().cancel()
            view.visibility = View.INVISIBLE
            moveTo(hiddenOffset())
        } else if (animated) {
            view.visibility = View.VISIBLE
            view.clearAnimation()
            if (isInPlace) {
                val offset = hiddenOffset()
                view.animate().setDuration(ANIMATION_MILLIS).translationX(offset.x).translationY(offset.y)
            }
        } else {
            moveTo(hiddenOffset())
        }
    }

    fun closeOptions() = hideStrip()

    fun focus() {
        view.requestFocus(View.FOCUS_UP)
    }

    fun clearFocus() {
        view.clearFocus()
    }

    fun onLayoutChanged() {
        if (view.visibility == View.VISIBLE && !dragging && strip.visibility != View.VISIBLE) resolveOverlap()
    }

    fun place(defaultOnLeft: Boolean, reservedLeft: Int, reservedTop: Int, reservedRight: Int) {
        val savedPosition = CarBrowserSettings.getCarFullscreenControlsPosition(context, host.layoutKey)
        if (savedPosition != null) {
            val area = host.videoArea()
            if (area == null) {
                view.post { place(defaultOnLeft, reservedLeft, reservedTop, reservedRight) }
                return
            }
            val (xFraction, yFraction) = savedPosition
            applyBox(
                FullscreenControlsPlacement.clampToArea(
                    area.left + CarMenuBubblePlacement.toOffset(xFraction, area.width.toInt()),
                    area.top + CarMenuBubblePlacement.toOffset(yFraction, area.height.toInt()),
                    view.width.toFloat(), view.height.toFloat(), area
                )
            )
            return
        }
        val params = view.layoutParams as FrameLayout.LayoutParams
        val margin = context.resources.getDimensionPixelSize(R.dimen.car_fullscreen_menu_margin)
        params.setMargins(margin + reservedLeft, margin + reservedTop, margin + reservedRight, margin)
        params.gravity = Gravity.TOP or if (defaultOnLeft) Gravity.START else Gravity.END
        view.layoutParams = params
    }

    private fun chooseFullscreenMode(native: Boolean) {
        Timber.tag(TAG).d("fullscreen mode native=$native")
        setNativeFullscreen(native)
        host.onFullscreenModeChanged(native)
    }

    private fun moveCover(step: Int) {
        coverPosition = MediaPosition.clamp(coverPosition + step)
        Timber.tag(TAG).d("cover position $coverPosition")
        host.onCoverPositionChanged(coverPosition)
    }

    private fun showStrip(anchorId: Int, options: List<Int>) {
        hideStrip()
        (AUTO_OPTIONS + COVER_OPTIONS).forEach {
            view.findViewById<View>(it).visibility = if (it in options) View.VISIBLE else View.GONE
        }
        strip.visibility = View.VISIBLE
        strip.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val stripHeight = strip.measuredHeight + 2 * (strip.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        val area = host.videoArea()
        val opensAbove = area != null && view.top + bar.height + stripHeight > area.top + area.height
        if (opensAbove) {
            view as ViewGroup
            view.removeView(strip)
            view.addView(strip, 0)
            shiftTop(-stripHeight)
        }
        Timber.tag(TAG).d("strip for ${context.resources.getResourceEntryName(anchorId)} above=$opensAbove")
        view.post { strip.translationX = horizontalOffsetOf(view.findViewById(anchorId)) }
    }

    private fun hideStrip() {
        if (strip.visibility != View.VISIBLE) return
        strip.visibility = View.GONE
        if (stripShift != 0) {
            view as ViewGroup
            view.removeView(strip)
            view.addView(strip)
            shiftTop(-stripShift)
        }
    }

    private fun shiftTop(delta: Int) {
        stripShift += delta
        val params = view.layoutParams as FrameLayout.LayoutParams
        params.topMargin += delta
        view.layoutParams = params
    }

    private fun horizontalOffsetOf(anchor: View): Float {
        val anchorLocation = IntArray(2).also { anchor.getLocationInWindow(it) }
        val stripLocation = IntArray(2).also { view.getLocationInWindow(it) }
        return (anchorLocation[0] - stripLocation[0] - strip.paddingStart).toFloat()
    }

    private fun onTap(id: Int, action: () -> Unit) {
        val option = view.findViewById<View>(id)
        option.setOnClickListener {
            action()
            keepVisible()
        }
        option.setOnFocusChangeListener { _, _ -> keepVisible() }
    }

    private fun keepVisible() {
        showBriefly()
        host.onInteraction()
    }

    private fun hiddenOffset(): FullscreenControlsPlacement.Offset {
        val area = host.videoArea()
        if (area == null || view.height <= 0) {
            val params = view.layoutParams as FrameLayout.LayoutParams
            val height = if (view.height > 0) view.height else FALLBACK_HEIGHT_PX
            return FullscreenControlsPlacement.Offset(0f, -(height + params.topMargin).toFloat())
        }
        return FullscreenControlsPlacement.offsetOutThroughNearestEdge(currentBox(), area)
    }

    private fun moveTo(offset: FullscreenControlsPlacement.Offset) {
        view.translationX = offset.x
        view.translationY = offset.y
    }

    private fun onHandleTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> startDrag(event)
            MotionEvent.ACTION_MOVE -> dragTo(event)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> finishDrag()
        }
        return true
    }

    private fun startDrag(event: MotionEvent) {
        dragDownRawX = event.rawX
        dragDownRawY = event.rawY
        dragStartLeft = view.left.toFloat()
        dragStartTop = view.top.toFloat()
        dragging = false
        view.removeCallbacks(hideRunnable)
        host.onDragStarted()
    }

    private fun dragTo(event: MotionEvent) {
        val dx = event.rawX - dragDownRawX
        val dy = event.rawY - dragDownRawY
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        if (!dragging && Math.hypot(dx.toDouble(), dy.toDouble()) < touchSlop) return
        dragging = true
        val area = host.videoArea() ?: return
        applyBox(
            FullscreenControlsPlacement.clampToArea(
                dragStartLeft + dx, dragStartTop + dy,
                view.width.toFloat(), view.height.toFloat(), area
            )
        )
    }

    private fun finishDrag() {
        if (dragging) resolveOverlap(persistPosition = true)
        dragging = false
        host.onDragFinished()
        view.postDelayed(hideRunnable, AUTO_HIDE_DELAY_MILLIS)
    }

    private fun resolveOverlap(persistPosition: Boolean = false) {
        val area = host.videoArea() ?: return
        val resolved = FullscreenControlsPlacement.avoidOverlap(currentBox(), host.obstacles(), area)
        applyBox(resolved)
        if (persistPosition || CarBrowserSettings.getCarFullscreenControlsPosition(context, host.layoutKey) != null) {
            CarBrowserSettings.setCarFullscreenControlsPosition(
                context,
                host.layoutKey,
                CarMenuBubblePlacement.toFraction(resolved.left - area.left, area.width.toInt()),
                CarMenuBubblePlacement.toFraction(resolved.top - area.top, area.height.toInt())
            )
        }
    }

    private fun enlargeTopIcon(button: TextView) {
        val icon = button.compoundDrawablesRelative[1] ?: return
        val size = context.resources.getDimensionPixelSize(R.dimen.car_fullscreen_menu_icon_size)
        icon.setBounds(0, 0, size, size)
        button.setCompoundDrawablesRelative(null, icon, null, null)
    }

    private fun currentBox() = Box(view.left.toFloat(), view.top.toFloat(), view.width.toFloat(), view.height.toFloat())

    private fun applyBox(box: Box) {
        val params = view.layoutParams as FrameLayout.LayoutParams
        val gravity = Gravity.TOP or Gravity.START
        val left = box.left.toInt()
        val top = box.top.toInt()
        val unchanged = params.gravity == gravity && params.leftMargin == left && params.topMargin == top &&
            params.rightMargin == 0 && params.bottomMargin == 0
        if (unchanged) return
        params.gravity = gravity
        params.setMargins(left, top, 0, 0)
        view.layoutParams = params
    }

    private companion object {
        const val ANIMATION_MILLIS = 200L
        const val AUTO_HIDE_DELAY_MILLIS = 3000L
        const val FALLBACK_HEIGHT_PX = 500
        const val COVER_STEP = 10
        const val TAG = "FullscreenControls"
        val AUTO_OPTIONS = listOf(R.id.auto_mode_plugin, R.id.auto_mode_native)
        val COVER_OPTIONS = listOf(R.id.cover_position_up, R.id.cover_position_down)
        val ASPECT_RATIO_OPTIONS = listOf(
            R.id.aspect_ratio_contain to AspectRatio.CONTAIN,
            R.id.aspect_ratio_cover to AspectRatio.COVER,
            R.id.aspect_ratio_fill to AspectRatio.FILL
        )
    }
}
