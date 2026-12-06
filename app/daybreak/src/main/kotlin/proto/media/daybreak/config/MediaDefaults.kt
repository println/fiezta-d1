package proto.media.daybreak.config

object MediaDefaults {
    const val COMMAND_TIMEOUT_MILLIS = 2_000L
    const val QUEUE_WINDOW_RADIUS = 25
    const val PREVIOUS_RESTARTS_AFTER_MILLIS = 3_000L
    const val UNKNOWN_CURSOR = -1
    const val TRACK_IDENTITY_SEPARATOR = "|"
    const val MILLIS_PER_SECOND = 1_000
    const val HISTORY_MIN_PLAY_MILLIS = 20_000L
    const val HISTORY_RETENTION_MILLIS = 90L * 24 * 60 * 60 * 1_000
}
