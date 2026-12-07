package proto.media.fiezta.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.net.HttpURLConnection
import java.net.URL
import timber.log.Timber

internal object Artwork {

    private const val TAG = "PlayerArtwork"
    private const val TIMEOUT_MS = 10_000

    // Android Auto ignores artwork larger than this, and the bitmap crosses Binder on every update.
    private const val MAX_SIDE_PX = 256

    fun download(url: String): Bitmap? = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.inputStream.use { BitmapFactory.decodeStream(it) }
            .also { connection.disconnect() }
            ?.let(::toCarArtwork)
    } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Artwork download failed")
        null
    }

    // Android Auto lays the card out around a square cover; publishing METADATA_KEY_ALBUM_ART_URI
    // instead would make it download the original and ignore this crop.
    private fun toCarArtwork(bitmap: Bitmap): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        if (side <= MAX_SIDE_PX) return square
        return Bitmap.createScaledBitmap(square, MAX_SIDE_PX, MAX_SIDE_PX, true)
    }
}
