package proto.media.fiezta.hyflex.gearhead

data class BackgroundAudioPolicy(
    val shrinkAfterMillis: Long = 5_000L,
    val shrunkWidth: Int = 320,
    val shrunkHeight: Int = 180
)
