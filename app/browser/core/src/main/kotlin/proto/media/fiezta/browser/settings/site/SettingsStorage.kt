package proto.media.fiezta.browser.settings.site

import android.content.Context
import android.content.SharedPreferences
import okhttp3.HttpUrl
import proto.media.fiezta.browser.sitedata.SiteDataStore
import proto.media.fiezta.browser.sitedata.SiteKey
import proto.media.fiezta.browser.permissions.SitePermission
import proto.media.fiezta.browser.settings.BrowserSettings

object SettingsStorage {

    fun getDesktopOverride(context: Context?, host: String?): Boolean? {
        return get(context, SiteKey.DESKTOP, host)
    }

    fun setDesktopOverride(context: Context, host: String?, enabled: Boolean) {
        set(context, SiteKey.DESKTOP, host, enabled)
    }

    fun getAdBlockOverride(context: Context?, host: String?): Boolean? {
        return get(context, SiteKey.AD_BLOCK, host)
    }

    fun setAdBlockOverride(context: Context, host: String?, enabled: Boolean) {
        set(context, SiteKey.AD_BLOCK, host, enabled)
    }

    fun isDesktopEnabledForHost(context: Context?, host: String?): Boolean {
        return getDesktopOverride(context, host) ?: false
    }

    fun isAdBlockEnabledForHost(context: Context, host: String?): Boolean {
        return getAdBlockOverride(context, host) ?: BrowserSettings.isAdBlockEnabled(context)
    }

    fun isAutoFullscreenEnabledForHost(context: Context, host: String?): Boolean {
        return get(context, SiteKey.AUTO_FULLSCREEN, host) ?: false
    }

    fun setAutoFullscreenEnabled(context: Context, host: String?, enabled: Boolean) {
        val domain = domainKey(host) ?: return
        if (enabled) SiteDataStore.putBoolean(context, domain, SiteKey.AUTO_FULLSCREEN, true)
        else SiteDataStore.remove(context, domain, SiteKey.AUTO_FULLSCREEN)
    }

    fun isNativeFullscreenForHost(context: Context, host: String?): Boolean {
        return get(context, SiteKey.FULLSCREEN_NATIVE, host) ?: false
    }

    fun setNativeFullscreen(context: Context, host: String?, native: Boolean) {
        val domain = domainKey(host) ?: return
        if (native) SiteDataStore.putBoolean(context, domain, SiteKey.FULLSCREEN_NATIVE, true)
        else SiteDataStore.remove(context, domain, SiteKey.FULLSCREEN_NATIVE)
    }

    fun coverPosition(context: Context, host: String?): Int {
        val domain = domainKey(host) ?: return 0
        return SiteDataStore.getInt(context, domain, SiteKey.COVER_POSITION) ?: 0
    }

    fun setCoverPosition(context: Context, host: String?, position: Int) {
        val domain = domainKey(host) ?: return
        if (position == 0) SiteDataStore.remove(context, domain, SiteKey.COVER_POSITION)
        else SiteDataStore.putInt(context, domain, SiteKey.COVER_POSITION, position)
    }

    fun microphonePermission(context: Context, host: String?): SitePermission =
        when (get(context, SiteKey.MICROPHONE, host)) {
            true -> SitePermission.ALLOWED
            false -> SitePermission.DENIED
            null -> SitePermission.ASK
        }

    fun setMicrophonePermission(context: Context, host: String?, permission: SitePermission) {
        val domain = domainKey(host) ?: return
        if (permission == SitePermission.ASK) SiteDataStore.remove(context, domain, SiteKey.MICROPHONE)
        else SiteDataStore.putBoolean(context, domain, SiteKey.MICROPHONE, permission == SitePermission.ALLOWED)
    }

    fun registerChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        SiteDataStore.registerChangeListener(context, listener)
    }

    fun unregisterChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        SiteDataStore.unregisterChangeListener(context, listener)
    }

    private fun get(context: Context?, key: SiteKey, host: String?): Boolean? {
        val domain = domainKey(host) ?: return null
        return context?.let { SiteDataStore.getBoolean(it, domain, key) }
    }

    private fun set(context: Context, key: SiteKey, host: String?, enabled: Boolean) {
        val domain = domainKey(host) ?: return
        SiteDataStore.putBoolean(context, domain, key, enabled)
    }

    fun domainKey(host: String?): String? {
        if (host.isNullOrBlank()) {
            return null
        }
        val lower = host.trim().lowercase()
        return registrableDomain(lower) ?: lower
    }

    private fun registrableDomain(host: String): String? {
        return try {
            HttpUrl.Builder().scheme("https").host(host).build().topPrivateDomain()
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
