package proto.media.fiezta.browser.car.voice

class PendingCommand {

    private var command: VoiceCommand? = null

    val isHeld: Boolean
        get() = command != null

    fun hold(command: VoiceCommand) {
        this.command = command
    }

    fun take(): VoiceCommand? = command.also { command = null }

    fun clear() {
        command = null
    }
}
