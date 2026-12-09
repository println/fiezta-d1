package proto.media.fiezta.browser.enhancements

enum class VideoLook(val value: String, internal val matrix: ColorMatrix) {
    OFF("off", ColorMatrix.IDENTITY),
    VIVID("vivid", ColorMatrix.saturation(1.2f) * ColorMatrix.contrast(1.08f)),
    CINEMA(
        "cinema",
        ColorMatrix.contrast(1.1f) * ColorMatrix.channels(
            floatArrayOf(1.08f, 0.06f, -0.08f, -0.02f),
            floatArrayOf(-0.02f, 1.02f, 0.02f, 0f),
            floatArrayOf(-0.1f, 0.12f, 1.1f, 0.03f)
        )
    ),
    FILM("film", ColorMatrix.warmth(0.03f) * ColorMatrix.saturation(0.9f) * ColorMatrix.contrast(0.9f)),
    RETRO("retro", ColorMatrix.warmth(0.08f) * ColorMatrix.saturation(0.8f) * ColorMatrix.contrast(0.85f)),
    BRIGHT("bright", ColorMatrix.contrast(1.05f) * ColorMatrix.brightness(1.1f));

    companion object {
        val DEFAULT = VIVID

        fun parse(value: String?): VideoLook = entries.firstOrNull { it.value == value } ?: DEFAULT
    }
}

object VideoEnhancement {

    const val TEMPERATURE_RANGE = 5
    private const val WARMTH_PER_STEP = 0.02f
    private const val NIGHT_BRIGHTNESS = 0.85f

    fun colorMatrix(look: VideoLook, temperature: Int, dimmedForNight: Boolean): FloatArray? {
        val steps = temperature.coerceIn(-TEMPERATURE_RANGE, TEMPERATURE_RANGE)
        var matrix = ColorMatrix.warmth(steps * WARMTH_PER_STEP) * look.matrix
        if (dimmedForNight) matrix = ColorMatrix.brightness(NIGHT_BRIGHTNESS) * matrix
        return matrix.takeUnless { it == ColorMatrix.IDENTITY }?.values()
    }
}

internal data class ColorMatrix(private val rows: List<List<Float>>) {

    operator fun times(other: ColorMatrix): ColorMatrix = ColorMatrix(
        List(4) { row ->
            List(5) { column ->
                val sum = (0 until 4).sumOf { k -> (rows[row][k] * other.rows[k][column]).toDouble() }.toFloat()
                if (column == 4) sum + rows[row][4] else sum
            }
        }
    )

    fun values(): FloatArray = rows.flatten().toFloatArray()

    companion object {
        private const val RED_LUMA = 0.2126f
        private const val GREEN_LUMA = 0.7152f
        private const val BLUE_LUMA = 0.0722f

        val IDENTITY = scale(1f, 1f, 1f)

        fun channels(red: FloatArray, green: FloatArray, blue: FloatArray) = ColorMatrix(
            listOf(
                listOf(red[0], red[1], red[2], 0f, red[3]),
                listOf(green[0], green[1], green[2], 0f, green[3]),
                listOf(blue[0], blue[1], blue[2], 0f, blue[3]),
                listOf(0f, 0f, 0f, 1f, 0f)
            )
        )

        fun brightness(factor: Float) = scale(factor, factor, factor)

        fun warmth(amount: Float) = scale(1f + amount, 1f, 1f - amount)

        fun contrast(factor: Float): ColorMatrix {
            val offset = (1f - factor) / 2f
            return channels(
                floatArrayOf(factor, 0f, 0f, offset),
                floatArrayOf(0f, factor, 0f, offset),
                floatArrayOf(0f, 0f, factor, offset)
            )
        }

        fun saturation(factor: Float): ColorMatrix {
            val red = RED_LUMA * (1 - factor)
            val green = GREEN_LUMA * (1 - factor)
            val blue = BLUE_LUMA * (1 - factor)
            return channels(
                floatArrayOf(red + factor, green, blue, 0f),
                floatArrayOf(red, green + factor, blue, 0f),
                floatArrayOf(red, green, blue + factor, 0f)
            )
        }

        private fun scale(red: Float, green: Float, blue: Float) = channels(
            floatArrayOf(red, 0f, 0f, 0f),
            floatArrayOf(0f, green, 0f, 0f),
            floatArrayOf(0f, 0f, blue, 0f)
        )
    }
}
