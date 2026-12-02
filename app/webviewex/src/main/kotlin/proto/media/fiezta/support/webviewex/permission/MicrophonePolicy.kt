package proto.media.fiezta.support.webviewex.permission

import java.net.URI

sealed class MicrophoneDecision {
    object Deny : MicrophoneDecision()
    object Allow : MicrophoneDecision()
    data class Ask(val host: String) : MicrophoneDecision()
}

object MicrophonePolicy {

    fun decide(pageUrl: String?, allowed: (url: String) -> Boolean): MicrophoneDecision {
        val uri = pageUrl?.let { runCatching { URI(it) }.getOrNull() } ?: return MicrophoneDecision.Deny
        val host = uri.host
        if (uri.scheme != "https" || host.isNullOrBlank()) return MicrophoneDecision.Deny
        return if (allowed(pageUrl)) MicrophoneDecision.Allow else MicrophoneDecision.Ask(host)
    }
}
