package proto.media.hyflex.androidauto

data class BackgroundAudioPolicy(
    val shrinkAfterPlayedSeconds: Double = 1.0,
    val shrunkWidth: Int = 320,
    val shrunkHeight: Int = 180
)
