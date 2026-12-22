package proto.media.fiezta.browser.sitedata
import android.webkit.CookieManager

object CookieUtils {

    @JvmStatic
    fun flush() {
        CookieManager.getInstance().flush()
    }
}
