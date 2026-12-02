package proto.media.fiezta.features.domain.core.bookmarks

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import proto.media.fiezta.features.domain.core.settings.SiteDataStore
import proto.media.fiezta.features.domain.core.settings.SiteKey

object SiteColorStore {
    private const val SAMPLE_SIZE = 32

    fun colorOf(context: Context, url: String?): Int? {
        val domain = SiteColor.domainOf(url) ?: return null
        return SiteDataStore.getInt(context, domain, SiteKey.COLOR)
    }

    fun learnFromIcon(context: Context, url: String?, icon: Bitmap) {
        val domain = SiteColor.domainOf(url) ?: return
        val color = SiteColor.ofIcon(pixelsOf(icon)) ?: return
        if (SiteDataStore.getInt(context, domain, SiteKey.COLOR) == color) return
        SiteDataStore.putInt(context, domain, SiteKey.COLOR, color)
    }

    fun registerChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        SiteDataStore.registerChangeListener(context, listener)
    }

    fun unregisterChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        SiteDataStore.unregisterChangeListener(context, listener)
    }

    private fun pixelsOf(icon: Bitmap): IntArray {
        val sample = Bitmap.createScaledBitmap(icon.copy(Bitmap.Config.ARGB_8888, false), SAMPLE_SIZE, SAMPLE_SIZE, true)
        return IntArray(SAMPLE_SIZE * SAMPLE_SIZE).also { sample.getPixels(it, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE) }
    }
}
