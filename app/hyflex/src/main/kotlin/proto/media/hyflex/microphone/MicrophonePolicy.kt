package proto.media.hyflex.microphone

import java.net.URI

object MicrophonePolicy {

    fun requestingHost(pageUrl: String?): String? {
        val uri = pageUrl?.let { runCatching { URI(it) }.getOrNull() } ?: return null
        return uri.host?.takeIf { uri.scheme == "https" && it.isNotBlank() }
    }
}
