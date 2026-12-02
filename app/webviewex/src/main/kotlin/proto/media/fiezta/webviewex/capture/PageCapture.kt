package proto.media.fiezta.webviewex.capture

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.TypedValue
import android.webkit.WebView
import java.io.ByteArrayOutputStream

internal object PageCapture {

    fun capture(view: WebView, sizeDp: Float, callback: (ByteArray?) -> Unit) {
        view.scrollTo(0, 0)
        view.post {
            val width = view.measuredWidth
            val height = view.measuredHeight
            if (width <= 0 || height <= 0) {
                callback(null)
                return@post
            }
            val page = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(page))
            val targetWidth = THUMBNAIL_DENSITY * TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, sizeDp, view.resources.displayMetrics)
            val (thumbWidth, thumbHeight) = thumbnailSize(width, height, targetWidth)
            val stream = ByteArrayOutputStream()
            Bitmap.createScaledBitmap(page, thumbWidth, thumbHeight, false).compress(Bitmap.CompressFormat.JPEG, 100, stream)
            callback(stream.toByteArray())
        }
    }

    fun thumbnailSize(pageWidth: Int, pageHeight: Int, targetWidth: Float): Pair<Int, Int> =
        targetWidth.toInt() to (targetWidth / (pageWidth.toFloat() / pageHeight.toFloat())).toInt()

    private const val THUMBNAIL_DENSITY = 3
}
