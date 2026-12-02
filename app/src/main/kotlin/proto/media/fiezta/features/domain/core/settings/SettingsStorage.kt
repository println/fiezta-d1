package proto.media.fiezta.features.domain.core.settings

import android.content.Context
import android.content.SharedPreferences
import okhttp3.HttpUrl

object SettingsStorage {

    @JvmStatic
    fun getDesktopOverride(context: Context?, host: String?): Boolean? {
        return get(context, SiteKey.DESKTOP, host)
    }

    @JvmStatic
    fun setDesktopOverride(context: Context, host: String?, enabled: Boolean) {
        set(context, SiteKey.DESKTOP, host, enabled)
    }

    @JvmStatic
    fun getAdBlockOverride(context: Context?, host: String?): Boolean? {
        return get(context, SiteKey.AD_BLOCK, host)
    }

    @JvmStatic
    fun setAdBlockOverride(context: Context, host: String?, enabled: Boolean) {
        set(context, SiteKey.AD_BLOCK, host, enabled)
    }

    @JvmStatic
    fun isDesktopEnabledForHost(context: Context?, host: String?): Boolean {
        return getDesktopOverride(context, host) ?: false
    }

    @JvmStatic
    fun isAdBlockEnabledForHost(context: Context, host: String?): Boolean {
        return getAdBlockOverride(context, host) ?: SettingsUtils.isAdBlockEnabled(context)
    }

    fun isAutoFullscreenEnabledForHost(context: Context, host: String?): Boolean {
        return get(context, SiteKey.AUTO_FULLSCREEN, host) ?: false
    }

    fun setAutoFullscreenEnabled(context: Context, host: String?, enabled: Boolean) {
        val domain = domainKey(host) ?: return
        if (enabled) SiteDataStore.putBoolean(context, domain, SiteKey.AUTO_FULLSCREEN, true)
        else SiteDataStore.remove(context, domain, SiteKey.AUTO_FULLSCREEN)
    }

    fun isMicrophoneAllowedForHost(context: Context, host: String?): Boolean {
        return get(context, SiteKey.MICROPHONE, host) ?: false
    }

    fun allowMicrophone(context: Context, host: String?) {
        set(context, SiteKey.MICROPHONE, host, true)
    }

    @JvmStatic
    fun registerChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        SiteDataStore.registerChangeListener(context, listener)
    }

    @JvmStatic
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

    internal fun domainKey(host: String?): String? {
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
