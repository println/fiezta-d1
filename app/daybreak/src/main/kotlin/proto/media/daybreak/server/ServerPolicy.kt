package proto.media.daybreak.server

import proto.media.daybreak.config.MediaDefaults

data class ServerPolicy(
    val commandTimeoutMillis: Long = MediaDefaults.COMMAND_TIMEOUT_MILLIS
) {
    companion object {
        val DEFAULT = ServerPolicy()
    }
}
