package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.util.AttributeSet
import proto.media.fiezta.browser.enhancements.AudioEffect
import proto.media.fiezta.browser.enhancements.AudioMode
import proto.media.fiezta.browser.phone.R

class AudioModePreference(context: Context, attrs: AttributeSet?) : ModeListPreference(context, attrs) {

    override val modes = listOf(
        mode(AudioMode.OFF, R.string.settings_audio_mode_off, R.string.settings_audio_mode_off_description),
        mode(AudioMode.STANDARD, R.string.settings_audio_mode_standard, R.string.settings_audio_mode_standard_description),
        mode(AudioMode.VOICE, R.string.settings_audio_mode_voice, R.string.settings_audio_mode_voice_description, CAR),
        mode(AudioMode.LOUDNESS, R.string.settings_audio_mode_loudness, R.string.settings_audio_mode_loudness_description, CAR),
        mode(AudioMode.CAR, R.string.settings_audio_mode_car, R.string.settings_audio_mode_car_description, CAR),
        mode(AudioMode.TRAVEL, R.string.settings_audio_mode_travel, R.string.settings_audio_mode_travel_description, CAR),
        mode(AudioMode.BASS, R.string.settings_audio_mode_bass, R.string.settings_audio_mode_bass_description, HOME),
        mode(AudioMode.V_SHAPE, R.string.settings_audio_mode_v_shape, R.string.settings_audio_mode_v_shape_description, HOME),
        mode(AudioMode.NIGHT, R.string.settings_audio_mode_night, R.string.settings_audio_mode_night_description, HOME),
        mode(AudioMode.BBC_DIP, R.string.settings_audio_mode_bbc_dip, R.string.settings_audio_mode_bbc_dip_description, HOME),
        mode(AudioMode.TREBLE, R.string.settings_audio_mode_treble, R.string.settings_audio_mode_treble_description, HOME),
        mode(AudioMode.HARMAN, R.string.settings_audio_mode_harman, R.string.settings_audio_mode_harman_description, HEADPHONES),
        mode(AudioMode.VDSF, R.string.settings_audio_mode_vdsf, R.string.settings_audio_mode_vdsf_description, HEADPHONES),
        mode(AudioMode.DIFFUSE_FIELD, R.string.settings_audio_mode_diffuse_field, R.string.settings_audio_mode_diffuse_field_description, HEADPHONES),
        mode(AudioMode.NATURAL, R.string.settings_audio_mode_natural, R.string.settings_audio_mode_natural_description, HEADPHONES)
    )

    private fun mode(audio: AudioMode, name: Int, description: Int, section: Int? = null) =
        Mode(audio.value, name, description, audio == AudioMode.DEFAULT, section)

    private companion object {
        val CAR = R.string.settings_audio_section_car
        val HOME = R.string.settings_audio_section_home
        val HEADPHONES = R.string.settings_audio_section_headphones
    }
}

class AudioEffectPreference(context: Context, attrs: AttributeSet?) : ModeListPreference(context, attrs) {

    override val modes = listOf(
        effect(AudioEffect.NONE, R.string.settings_audio_effect_none, R.string.settings_audio_effect_none_description),
        effect(AudioEffect.WIDE, R.string.settings_audio_effect_wide, R.string.settings_audio_effect_wide_description),
        effect(AudioEffect.HALL, R.string.settings_audio_effect_hall, R.string.settings_audio_effect_hall_description)
    )

    private fun effect(effect: AudioEffect, name: Int, description: Int) =
        Mode(effect.value, name, description, effect == AudioEffect.DEFAULT)
}
