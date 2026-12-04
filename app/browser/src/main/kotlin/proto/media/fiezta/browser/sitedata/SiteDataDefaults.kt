package proto.media.fiezta.browser.sitedata

import proto.media.fiezta.browser.settings.site.SettingsStorage
import android.content.Context
import org.json.JSONObject
import proto.media.fiezta.browser.permissions.SitePermission
import proto.media.fiezta.browser.settings.BrowserSettings

object SiteDataDefaults {

    private const val ASSET = "site-data/defaults.json"
    private const val MICROPHONE = "microphone"

    fun seedOnce(context: Context) {
        if (BrowserSettings.areSiteDataDefaultsSeeded(context)) return
        val defaults = JSONObject(context.assets.open(ASSET).bufferedReader().use { it.readText() })
        val hosts = defaults.getJSONArray(MICROPHONE)
        for (i in 0 until hosts.length()) SettingsStorage.setMicrophonePermission(context, hosts.getString(i), SitePermission.ALLOWED)
        BrowserSettings.markSiteDataDefaultsSeeded(context)
    }
}
