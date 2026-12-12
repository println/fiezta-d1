package proto.media.fiezta.browser.enhancements

enum class AudioMode(
    val value: String,
    private val filters: List<AudioFilter>,
    private val compressor: Compressor? = LEVELER,
    private val gain: Float = 1f
) {
    OFF("off", emptyList(), compressor = null),
    STANDARD("standard", emptyList(), gain = 1.3f),
    VOICE("voice", listOf(AudioFilter("highpass", 100f), AudioFilter("peaking", 3000f, gain = 3f)), gain = 1.3f),
    LOUDNESS("loudness", listOf(AudioFilter("lowshelf", 80f, gain = 4f), AudioFilter("highshelf", 8000f, gain = 2f)), gain = 1.3f),
    CAR("car", listOf(AudioFilter("lowshelf", 80f, gain = 8f), AudioFilter("highshelf", 7000f, gain = -3f))),
    TRAVEL(
        "travel",
        listOf(
            AudioFilter("lowshelf", 100f, gain = 5f),
            AudioFilter("peaking", 1000f, gain = -2f),
            AudioFilter("highshelf", 6000f, gain = -2f)
        )
    ),
    BASS("bass", listOf(AudioFilter("lowshelf", 120f, gain = 6f))),
    V_SHAPE(
        "v_shape",
        listOf(
            AudioFilter("lowshelf", 100f, gain = 5f),
            AudioFilter("peaking", 1000f, gain = -3f),
            AudioFilter("highshelf", 10000f, gain = 4f)
        )
    ),
    NIGHT("night", listOf(AudioFilter("lowshelf", 100f, gain = -4f)), compressor = NIGHT_LEVELER, gain = 1.5f),
    BBC_DIP("bbc_dip", listOf(AudioFilter("peaking", 2000f, gain = -2f, q = 0.7f))),
    TREBLE("treble", listOf(AudioFilter("highshelf", 6000f, gain = 4f))),
    HARMAN("harman", listOf(AudioFilter("lowshelf", 105f, gain = 6f), AudioFilter("highshelf", 2500f, gain = -2f))),
    VDSF("vdsf", listOf(AudioFilter("lowshelf", 200f, gain = 3f), AudioFilter("peaking", 3000f, gain = 2f))),
    DIFFUSE_FIELD("diffuse_field", listOf(AudioFilter("peaking", 3000f, gain = 3f))),
    NATURAL("natural", listOf(AudioFilter("lowshelf", 60f, gain = -2f), AudioFilter("highshelf", 8000f, gain = -1f)));

    fun chainJson(delayMillis: Int = 0, effect: AudioEffect = AudioEffect.NONE): String? {
        val delay = delayMillis.coerceIn(0, MAX_DELAY_MILLIS)
        if (this == OFF && delay == 0 && effect == AudioEffect.NONE) return null
        val filterJson = filters.joinToString(",") {
            """{"type":"${it.type}","frequency":${it.frequency},"gain":${it.gain},"q":${it.q}}"""
        }
        val compressorJson = compressor?.let { """{"threshold":${it.threshold},"ratio":${it.ratio}}""" } ?: "null"
        val effectJson = effect.takeUnless { it == AudioEffect.NONE }?.let { "\"${it.value}\"" } ?: "null"
        return """{"filters":[$filterJson],"compressor":$compressorJson,"gain":$gain,"delay":$delay,"effect":$effectJson}"""
    }

    companion object {
        val DEFAULT = STANDARD
        const val MAX_DELAY_MILLIS = 500
        const val DELAY_STEP_MILLIS = 25

        fun parse(value: String?): AudioMode = entries.firstOrNull { it.value == value } ?: DEFAULT
    }
}

enum class AudioEffect(val value: String) {
    NONE("none"),
    WIDE("wide"),
    HALL("hall");

    companion object {
        val DEFAULT = NONE

        fun parse(value: String?): AudioEffect = entries.firstOrNull { it.value == value } ?: DEFAULT
    }
}

private val LEVELER = Compressor(threshold = -24, ratio = 3)
private val NIGHT_LEVELER = Compressor(threshold = -40, ratio = 8)

private data class Compressor(val threshold: Int, val ratio: Int)

private data class AudioFilter(val type: String, val frequency: Float, val gain: Float = 0f, val q: Float = 1f)
