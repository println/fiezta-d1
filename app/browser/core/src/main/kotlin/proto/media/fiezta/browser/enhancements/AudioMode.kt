package proto.media.fiezta.browser.enhancements

enum class AudioMode(val value: String, private val filters: List<AudioFilter>, private val leveled: Boolean, private val gain: Float) {
    OFF("off", emptyList(), leveled = false, gain = 1f),
    STANDARD("standard", emptyList(), leveled = true, gain = 1.3f),
    VOICE(
        "voice",
        listOf(AudioFilter("highpass", 100f), AudioFilter("peaking", 2500f, gain = 5f)),
        leveled = true,
        gain = 1.3f
    ),
    BASS("bass", listOf(AudioFilter("lowshelf", 120f, gain = 6f)), leveled = true, gain = 1f),
    ROAD(
        "road",
        listOf(AudioFilter("lowshelf", 100f, gain = 5f), AudioFilter("highshelf", 6000f, gain = 4f)),
        leveled = true,
        gain = 1.3f
    );

    fun chainJson(): String? {
        if (this == OFF) return null
        val filterJson = filters.joinToString(",") {
            """{"type":"${it.type}","frequency":${it.frequency},"gain":${it.gain},"q":${it.q}}"""
        }
        val compressor = if (leveled) """{"threshold":$COMPRESSOR_THRESHOLD_DB,"ratio":$COMPRESSOR_RATIO}""" else "null"
        return """{"filters":[$filterJson],"compressor":$compressor,"gain":$gain}"""
    }

    companion object {
        val DEFAULT = STANDARD
        private const val COMPRESSOR_THRESHOLD_DB = -24
        private const val COMPRESSOR_RATIO = 3

        fun parse(value: String?): AudioMode = entries.firstOrNull { it.value == value } ?: DEFAULT
    }
}

private data class AudioFilter(val type: String, val frequency: Float, val gain: Float = 0f, val q: Float = 1f)
