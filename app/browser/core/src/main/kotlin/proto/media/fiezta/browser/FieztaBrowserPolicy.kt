package proto.media.fiezta.browser

import android.content.Context
import proto.media.hyflex.api.HyflexPolicy
import proto.media.fiezta.browser.adblock.AdBlockUtils
import proto.media.fiezta.browser.permissions.MicrophoneAccess
import proto.media.fiezta.browser.permissions.MicrophonePrompt
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.settings.site.SettingsStorage

open class FieztaBrowserPolicy(private val context: Context) : HyflexPolicy {

    var microphonePrompt: MicrophonePrompt? = null

    override fun prefersDesktop(host: String?): Boolean = SettingsStorage.isDesktopEnabledForHost(context, host)

    override fun isRequestBlocked(url: String, pageHost: String?): Boolean =
        SettingsStorage.isAdBlockEnabledForHost(context, pageHost) && AdBlockUtils.isBlocked(url)

    override fun thirdPartyCookiesAllowed(): Boolean = BrowserSettings.isThirdPartyCookiesAllowed(context)

    override fun requestMicrophone(host: String, answer: (Boolean) -> Unit) {
        MicrophoneAccess.storedAnswer(SettingsStorage.microphonePermission(context, host))?.let { return answer(it) }
        val prompt = microphonePrompt ?: return answer(false)
        prompt.ask(host) { choice ->
            MicrophoneAccess.toRemember(choice)?.let { SettingsStorage.setMicrophonePermission(context, host, it) }
            answer(MicrophoneAccess.isGranted(choice))
        }
    }
}
