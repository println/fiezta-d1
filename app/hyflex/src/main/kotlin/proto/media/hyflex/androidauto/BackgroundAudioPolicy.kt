package proto.media.hyflex.androidauto

data class BackgroundAudioPolicy(
    val shrinkAfterMillis: Long = 5_000L,
    val shrunkWidth: Int = 320,
    val shrunkHeight: Int = 180
)
