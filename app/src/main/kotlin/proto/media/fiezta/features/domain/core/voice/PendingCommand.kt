package proto.media.fiezta.features.domain.core.voice

class PendingCommand(private val maxAgeMillis: Long) {

    private var command: VoiceCommand? = null
    private var heldAt = 0L

    val isHeld: Boolean
        get() = command != null

    fun hold(command: VoiceCommand, now: Long) {
        this.command = command
        heldAt = now
    }

    fun take(now: Long): VoiceCommand? {
        val held = command ?: return null
        command = null
        return if (now - heldAt <= maxAgeMillis) held else null
    }

    fun dropIfStale(now: Long): Boolean {
        if (command == null || now - heldAt <= maxAgeMillis) return false
        command = null
        return true
    }
}
