package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.preference.Preference
import android.util.AttributeSet
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import proto.media.fiezta.browser.enhancements.VideoEnhancement
import proto.media.fiezta.browser.phone.R

class TemperaturePreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private val range = VideoEnhancement.TEMPERATURE_RANGE

    init {
        layoutResource = R.layout.preference_slider
    }

    override fun onBindView(view: View) {
        super.onBindView(view)
        view.findViewById<TextView>(R.id.preference_slider_start).setText(R.string.settings_video_temperature_cooler)
        view.findViewById<TextView>(R.id.preference_slider_end).setText(R.string.settings_video_temperature_warmer)
        view.findViewById<SeekBar>(R.id.preference_slider).apply {
            max = range * 2
            progress = getPersistedInt(0) + range
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) persistInt(progress - range)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }
    }
}
