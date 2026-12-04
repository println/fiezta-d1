package proto.media.fiezta.browser

import android.content.Context
import proto.media.hyflex.api.HyflexPolicy

open class FieztaBrowserPolicy(private val context: Context) : HyflexPolicy {

    var microphonePrompt: MicrophonePrompt? = null

    override fun prefersDesktop(host: String?): Boolean = SettingsStorage.isDesktopEnabledForHost(context, host)

    override fun isRequestBlocked(url: String, pageHost: String?): Boolean =
        SettingsStorage.isAdBlockEnabledForHost(context, pageHost) && AdBlockUtils.isBlocked(url)

    override fun thirdPartyCookiesAllowed(): Boolean = BrowserSettings.isThirdPartyCookiesAllowed(context)

    override fun requestMicrophone(host: String, answer: (Boolean) -> Unit) {
        MicrophoneAccess.storedAnswer(SettingsStorage.microphonePermission(context, host))?.let { return answer(it) }
        (microphonePrompt ?: yesNoPrompt).ask(host) { choice ->
            MicrophoneAccess.toRemember(choice)?.let { SettingsStorage.setMicrophonePermission(context, host, it) }
            answer(MicrophoneAccess.isGranted(choice))
        }
    }

    open fun askMicrophone(host: String, answer: (Boolean) -> Unit): Boolean = false

    private val yesNoPrompt = MicrophonePrompt { host, answer ->
        val asked = askMicrophone(host) { allowed -> answer(if (allowed) MicrophoneChoice.ALWAYS else null) }
        if (!asked) answer(null)
    }
}
