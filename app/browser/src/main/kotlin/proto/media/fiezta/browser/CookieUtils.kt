package proto.media.fiezta.browser
import android.webkit.CookieManager

object CookieUtils {

    @JvmStatic
    fun flush() {
        CookieManager.getInstance().flush()
    }
}
