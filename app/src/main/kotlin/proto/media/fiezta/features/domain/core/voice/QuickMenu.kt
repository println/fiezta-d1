package proto.media.fiezta.features.domain.core.voice

class QuickMenu(val items: List<QuickMenuItem> = QuickMenuItem.values().toList()) {

    var selected = 0
        private set

    val selectedItem: QuickMenuItem
        get() = items[selected]

    fun open() {
        selected = 0
    }

    fun move(forward: Boolean) {
        selected = (selected + if (forward) 1 else -1).mod(items.size)
    }
}

enum class QuickMenuItem(val command: VoiceCommand?) {
    HOME(VoiceCommand.HOME),
    RELOAD(VoiceCommand.RELOAD),
    FULL_SCREEN(VoiceCommand.FULL_SCREEN),
    BACK(null)
}
