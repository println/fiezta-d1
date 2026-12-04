package proto.media.fiezta.browser.permissions

enum class MicrophoneChoice { ALWAYS, ONCE, DENY }

fun interface MicrophonePrompt {
    fun ask(host: String, answer: (MicrophoneChoice?) -> Unit)
}
