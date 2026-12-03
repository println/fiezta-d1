package proto.media.fiezta.browser

import android.content.Context
import android.net.Uri
import proto.media.hyflex.api.HyflexPolicy

open class FieztaBrowserPolicy(private val context: Context) : HyflexPolicy {

    override fun prefersDesktop(host: String?): Boolean = SettingsStorage.isDesktopEnabledForHost(context, host)

    override fun isRequestBlocked(url: String, pageHost: String?): Boolean =
        SettingsStorage.isAdBlockEnabledForHost(context, pageHost) && AdBlockUtils.isBlocked(url)

    override fun microphoneAllowed(pageUrl: String): Boolean =
        SettingsStorage.isMicrophoneAllowedForHost(context, Uri.parse(pageUrl).host)

    override fun stripWebViewMarker(): Boolean = BrowserSettings.isStripWebViewUserAgent(context)

    override fun thirdPartyCookiesAllowed(): Boolean = BrowserSettings.isThirdPartyCookiesAllowed(context)

    override fun rememberMicrophoneAllowed(host: String) = SettingsStorage.allowMicrophone(context, host)
}
