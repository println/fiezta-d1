package proto.media.hyflex.api

import android.graphics.Color

data class HyflexTheme(
    val background: Int,
    val surface: Int,
    val text: Int,
    val mutedText: Int,
    val accent: Int,
    val accentText: Int,
    val secondaryAccent: Int,
    val statusText: Int,
    val iconTint: Int
) {
    companion object {
        val DARK = HyflexTheme(
            background = Color.rgb(17, 17, 17),
            surface = Color.rgb(34, 34, 34),
            text = Color.WHITE,
            mutedText = Color.LTGRAY,
            accent = Color.rgb(138, 180, 248),
            accentText = Color.BLACK,
            secondaryAccent = Color.rgb(68, 68, 68),
            statusText = Color.LTGRAY,
            iconTint = Color.WHITE
        )
    }
}
