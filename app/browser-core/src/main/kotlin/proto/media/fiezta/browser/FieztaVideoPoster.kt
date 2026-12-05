package proto.media.fiezta.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import proto.media.hyflex.api.HyflexTheme

private const val POSTER_WIDTH = 640
private const val POSTER_HEIGHT = 360
private const val LOGO_SIZE = POSTER_HEIGHT / 5

internal fun fieztaVideoPosters(context: Context, theme: HyflexTheme): List<Bitmap> =
    listOf(theme.accent, theme.secondaryAccent, theme.statusText, theme.iconTint).map { fieztaVideoPoster(context, theme.background, it) }

private fun fieztaVideoPoster(context: Context, background: Int, logoColor: Int): Bitmap {
    val poster = Bitmap.createBitmap(POSTER_WIDTH, POSTER_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(poster)
    canvas.drawColor(background)
    context.getDrawable(R.drawable.ic_fiezta_mark)?.mutate()?.apply {
        setTint(logoColor)
        val left = (POSTER_WIDTH - LOGO_SIZE) / 2
        val top = (POSTER_HEIGHT - LOGO_SIZE) / 2
        setBounds(left, top, left + LOGO_SIZE, top + LOGO_SIZE)
        draw(canvas)
    }
    return poster
}
