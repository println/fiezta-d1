package proto.media.fiezta.browser.car.page

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.AspectRatio
import proto.media.fiezta.browser.api.ObservableValue
import proto.media.fiezta.browser.api.PageAspectRatio
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.hyflex.navigation.HostName
import timber.log.Timber
import java.util.Locale

class CarPageAspectRatio(private val context: Context, private val browser: FieztaBrowser) : PageAspectRatio {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override val value = ObservableValue(AspectRatio.values().getOrNull(prefs.getInt(KEY, 0)))

    override fun set(ratio: AspectRatio) {
        Timber.tag(TAG).d("aspect ratio $ratio")
        value.value = ratio
        prefs.edit().putInt(KEY, ratio.ordinal).apply()
        reapply()
    }

    override fun reapply() {
        val ratio = value.value
        ratio?.let { browser.hyflex.page.setAspectRatio(it.name.lowercase(Locale.ROOT)) }
        val position = if (ratio == AspectRatio.COVER) SettingsStorage.coverPosition(context, HostName.of(browser.navigation.url)) else 0
        Timber.tag(TAG).d("media position $position for $ratio")
        browser.hyflex.page.setMediaPosition(position)
    }

    private companion object {
        const val TAG = "CarPageAspectRatio"
        const val PREFS = "car"
        const val KEY = "aspect_ratio"
    }
}
