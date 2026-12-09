package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.util.AttributeSet
import proto.media.fiezta.browser.enhancements.AudioMode
import proto.media.fiezta.browser.phone.R

class AudioModePreference(context: Context, attrs: AttributeSet?) : ModeListPreference(context, attrs) {

    override val modes = listOf(
        mode(AudioMode.OFF, R.string.settings_audio_mode_off, R.string.settings_audio_mode_off_description),
        mode(AudioMode.STANDARD, R.string.settings_audio_mode_standard, R.string.settings_audio_mode_standard_description),
        mode(AudioMode.VOICE, R.string.settings_audio_mode_voice, R.string.settings_audio_mode_voice_description),
        mode(AudioMode.BASS, R.string.settings_audio_mode_bass, R.string.settings_audio_mode_bass_description),
        mode(AudioMode.ROAD, R.string.settings_audio_mode_road, R.string.settings_audio_mode_road_description)
    )

    private fun mode(audio: AudioMode, name: Int, description: Int) = Mode(audio.value, name, description, audio == AudioMode.DEFAULT)
}
