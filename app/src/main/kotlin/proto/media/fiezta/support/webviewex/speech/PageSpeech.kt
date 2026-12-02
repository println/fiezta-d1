package proto.media.fiezta.support.webviewex.speech

interface PageSpeechRecognizer {
    fun listen(language: String, onResult: (transcripts: List<String>) -> Unit, onFailure: (error: String) -> Unit)
    fun stop()
}

object PageSpeechScript {

    const val BRIDGE_NAME = "webviewexspeech"

    fun heard(transcripts: List<String>): String =
        "window.__webviewexSpeech && window.__webviewexSpeech([${transcripts.joinToString(",", transform = ::jsString)}], null)"

    fun failed(error: String): String =
        "window.__webviewexSpeech && window.__webviewexSpeech(null, ${jsString(error)})"

    private fun jsString(text: String): String = buildString {
        append('"')
        text.forEach { c ->
            when {
                c == '"' || c == '\\' -> append('\\').append(c)
                c < ' ' || c == ' ' || c == ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        append('"')
    }
}

object PageSpeechErrors {
    const val NOT_ALLOWED = "not-allowed"
    const val ABORTED = "aborted"
    const val NO_SPEECH = "no-speech"
    const val NETWORK = "network"
    const val AUDIO_CAPTURE = "audio-capture"
    const val SERVICE_NOT_ALLOWED = "service-not-allowed"
}
