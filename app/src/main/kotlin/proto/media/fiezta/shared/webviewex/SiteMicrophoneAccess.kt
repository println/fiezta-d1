package proto.media.fiezta.shared.webviewex

import android.content.Context
import android.net.Uri
import proto.media.fiezta.features.domain.core.settings.SettingsStorage
import proto.media.fiezta.shared.plugins.AppPlugins
import proto.media.fiezta.support.plugins.injection.PluginResolver

object SiteMicrophoneAccess {

    fun request(
        context: Context,
        origin: Uri,
        ask: (host: String, answer: (Boolean) -> Unit) -> Unit,
        answer: (Boolean) -> Unit
    ) {
        val host = origin.host
        if (origin.scheme != "https" || host == null) return answer(false)
        val allowedByPlugin = PluginResolver(AppPlugins.source(context).stack()).allowsMicrophone(origin.toString())
        if (allowedByPlugin || SettingsStorage.isMicrophoneAllowedForHost(context, host)) return answer(true)
        ask(host) { allowed ->
            if (allowed) SettingsStorage.allowMicrophone(context, host)
            answer(allowed)
        }
    }
}
