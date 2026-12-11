package proto.media.fiezta.browser.car.voice

import android.content.res.Resources
import proto.media.fiezta.browser.car.R

fun carVoiceCommands(resources: Resources): VoiceCommands {
    fun rule(command: VoiceCommand, localized: Int, english: Int, anywhere: Boolean = false) =
        VoiceCommandRule(command, resources.getStringArray(localized).toList() + resources.getStringArray(english), anywhere)

    return VoiceCommands(
        listOf(
            rule(VoiceCommand.EXIT_FULL_SCREEN, R.array.voice_command_exit_full_screen, R.array.voice_command_exit_full_screen_english),
            rule(VoiceCommand.HOME, R.array.voice_command_home, R.array.voice_command_home_english, anywhere = true),
            rule(VoiceCommand.FULL_SCREEN, R.array.voice_command_full_screen, R.array.voice_command_full_screen_english, anywhere = true),
            rule(VoiceCommand.FULL_SCREEN, R.array.voice_command_enlarge, R.array.voice_command_enlarge_english),
            rule(VoiceCommand.BACK, R.array.voice_command_back, R.array.voice_command_back_english),
            rule(VoiceCommand.PLAY, R.array.voice_command_play, R.array.voice_command_play_english),
            rule(VoiceCommand.PAUSE, R.array.voice_command_pause, R.array.voice_command_pause_english)
        )
    )
}
