package proto.media.fiezta.browser.car.dialog.ui

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.gestures.WheelCommand
import proto.media.fiezta.browser.car.gestures.WheelCommandHandler
import proto.media.fiezta.browser.car.gestures.WheelFocus

class CarDialog(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs), WheelCommandHandler {

    enum class Theme(val panelBackground: Int, val countdownFill: Int) {
        DARK(R.drawable.car_fullscreen_menu_background, R.drawable.car_quick_menu_countdown_fill),
        VOICE(R.drawable.car_voice_command_background, R.drawable.car_voice_command_bar)
    }

    var wheelFocus: WheelFocus? = null
    var onCommand: (WheelCommand) -> Unit = {}
    var onClose: () -> Unit = { hide() }

    private val panel: LinearLayout
    private val countdown: View
    private val titleView: TextView
    private val content: FrameLayout
    private val deadlineMillis: Long
    private val closeWhenIdle = Runnable { onClose() }
    private var ready = false

    init {
        LayoutInflater.from(context).inflate(R.layout.car_dialog, this, true)
        panel = findViewById(R.id.car_dialog_panel)
        countdown = findViewById(R.id.car_dialog_countdown)
        titleView = findViewById(R.id.car_dialog_title)
        content = findViewById(R.id.car_dialog_content)
        val closeButton = findViewById<View>(R.id.car_dialog_close)
        val styled = context.obtainStyledAttributes(attrs, R.styleable.CarDialog)
        try {
            titleView.text = styled.getString(R.styleable.CarDialog_carDialogTitle)
            closeButton.visibility = if (styled.getBoolean(R.styleable.CarDialog_carCloseButton, false)) View.VISIBLE else View.GONE
            deadlineMillis = styled.getInt(R.styleable.CarDialog_carDeadlineMillis, 0).toLong()
            val theme = Theme.values()[styled.getInt(R.styleable.CarDialog_carDialogTheme, Theme.DARK.ordinal)]
            panel.setBackgroundResource(theme.panelBackground)
            countdown.setBackgroundResource(theme.countdownFill)
            if (styled.getBoolean(R.styleable.CarDialog_carFixedHeight, false)) fixHeight()
        } finally {
            styled.recycle()
        }
        countdown.visibility = if (deadlineMillis > 0) View.VISIBLE else View.GONE
        closeButton.setOnClickListener { onClose() }
        panel.clipToOutline = true
        setBackgroundResource(R.color.editOverlayScrim)
        isClickable = true
        elevation = resources.getDimension(R.dimen.car_dialog_elevation)
        ready = true
    }

    var title: CharSequence?
        get() = titleView.text
        set(value) {
            titleView.text = value
        }

    val isOpen: Boolean
        get() = visibility == View.VISIBLE

    val closeButton: View
        get() = findViewById(R.id.car_dialog_close)

    fun show() {
        visibility = View.VISIBLE
    }

    fun hide() {
        visibility = View.GONE
    }

    fun restartDeadline() {
        if (deadlineMillis <= 0 || !isOpen) return
        removeCallbacks(closeWhenIdle)
        postDelayed(closeWhenIdle, deadlineMillis)
        countdown.animate().cancel()
        countdown.post { countdown.pivotX = countdown.width.toFloat() }
        countdown.scaleX = 1f
        countdown.animate().scaleX(0f).setDuration(deadlineMillis).setInterpolator(LinearInterpolator()).start()
    }

    override fun handle(command: WheelCommand) {
        restartDeadline()
        onCommand(command)
    }

    override fun setVisibility(visibility: Int) {
        val changed = visibility != this.visibility
        super.setVisibility(visibility)
        if (!ready || !changed) return
        if (visibility == View.VISIBLE) opened() else closed()
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        (0 until childCount).map(::getChildAt).filter { it !== panel }.forEach { child ->
            removeView(child)
            content.addView(child)
        }
    }

    private fun opened() {
        bringToFront()
        wheelFocus?.take(this)
        restartDeadline()
    }

    private fun closed() {
        removeCallbacks(closeWhenIdle)
        countdown.animate().cancel()
        wheelFocus?.release(this)
    }

    private fun fixHeight() {
        panel.layoutParams.height = resources.getDimensionPixelSize(R.dimen.car_overlay_panel_height)
        content.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
    }
}
