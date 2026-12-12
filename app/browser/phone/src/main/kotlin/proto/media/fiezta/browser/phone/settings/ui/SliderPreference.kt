package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.preference.Preference
import android.util.AttributeSet
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import proto.media.fiezta.browser.enhancements.AudioMode
import proto.media.fiezta.browser.enhancements.VideoEnhancement
import proto.media.fiezta.browser.phone.R

abstract class SliderPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    protected abstract val minimum: Int
    protected abstract val maximum: Int
    protected open val step = 1
    protected abstract val startLabel: Int
    protected abstract val endLabel: Int

    protected open val marksCenter = false

    protected open fun valueText(value: Int): String? = null

    init {
        layoutResource = R.layout.preference_slider
    }

    override fun onBindView(view: View) {
        super.onBindView(view)
        view.findViewById<TextView>(R.id.preference_slider_start).setText(startLabel)
        view.findViewById<TextView>(R.id.preference_slider_end).setText(endLabel)
        view.findViewById<View>(R.id.preference_slider_center).visibility = if (marksCenter) View.VISIBLE else View.GONE
        val valueView = view.findViewById<TextView>(android.R.id.summary)
        fun showValue(value: Int) = valueText(value)?.let {
            valueView.text = it
            valueView.visibility = View.VISIBLE
        }
        showValue(getPersistedInt(0))
        view.findViewById<SeekBar>(R.id.preference_slider).apply {
            max = (maximum - minimum) / step
            progress = (getPersistedInt(0) - minimum) / step
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) showValue(minimum + progress * step)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) {
                    seekBar.parent.requestDisallowInterceptTouchEvent(true)
                }

                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    persistInt(minimum + seekBar.progress * step)
                }
            })
        }
    }
}

class TemperaturePreference(context: Context, attrs: AttributeSet?) : SliderPreference(context, attrs) {
    override val minimum = -VideoEnhancement.TEMPERATURE_RANGE
    override val maximum = VideoEnhancement.TEMPERATURE_RANGE
    override val startLabel = R.string.settings_video_temperature_cooler
    override val endLabel = R.string.settings_video_temperature_warmer
    override val marksCenter = true
}

class AudioDelayPreference(context: Context, attrs: AttributeSet?) : SliderPreference(context, attrs) {
    override val minimum = 0
    override val maximum = AudioMode.MAX_DELAY_MILLIS
    override val step = AudioMode.DELAY_STEP_MILLIS
    override val startLabel = R.string.settings_audio_delay_none
    override val endLabel = R.string.settings_audio_delay_max

    override fun valueText(value: Int): String = context.getString(R.string.settings_audio_delay_value, value)
}
