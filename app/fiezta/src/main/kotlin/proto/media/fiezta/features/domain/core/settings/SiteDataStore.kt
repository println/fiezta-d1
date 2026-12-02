package proto.media.fiezta.features.domain.core.settings

import android.content.Context
import android.content.SharedPreferences

object SiteDataStore {
    private const val PREFS = "site_data"
    private const val LEGACY_SITE_SETTINGS = "site_settings"
    private const val LEGACY_SITE_COLORS = "site_colors"

    fun getBoolean(context: Context, domain: String, key: SiteKey): Boolean? {
        val prefs = prefs(context)
        val stored = SiteDataKeys.of(domain, key)
        return if (prefs.contains(stored)) prefs.getBoolean(stored, false) else null
    }

    fun putBoolean(context: Context, domain: String, key: SiteKey, value: Boolean) {
        prefs(context).edit().putBoolean(SiteDataKeys.of(domain, key), value).apply()
    }

    fun getInt(context: Context, domain: String, key: SiteKey): Int? {
        val prefs = prefs(context)
        val stored = SiteDataKeys.of(domain, key)
        return if (prefs.contains(stored)) prefs.getInt(stored, 0) else null
    }

    fun putInt(context: Context, domain: String, key: SiteKey, value: Int) {
        prefs(context).edit().putInt(SiteDataKeys.of(domain, key), value).apply()
    }

    fun remove(context: Context, domain: String, key: SiteKey) {
        prefs(context).edit().remove(SiteDataKeys.of(domain, key)).apply()
    }

    fun entries(context: Context, domain: String): Map<String, Any?> {
        val prefix = SiteDataKeys.prefixOf(domain)
        return prefs(context).all
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { SiteDataKeys.entryName(it.key) }
            .toSortedMap()
    }

    fun forget(context: Context, domain: String) {
        val prefs = prefs(context)
        val prefix = SiteDataKeys.prefixOf(domain)
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    fun forgetAll(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun registerChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun migrateLegacyFiles(context: Context) {
        val siteSettings = context.getSharedPreferences(LEGACY_SITE_SETTINGS, Context.MODE_PRIVATE)
        val siteColors = context.getSharedPreferences(LEGACY_SITE_COLORS, Context.MODE_PRIVATE)
        if (siteSettings.all.isEmpty() && siteColors.all.isEmpty()) return
        val editor = prefs(context).edit()
        siteSettings.all.forEach { (legacyKey, value) ->
            val key = SiteDataKeys.fromLegacySiteSettings(legacyKey)
            if (key != null && value is Boolean) editor.putBoolean(key, value)
        }
        siteColors.all.forEach { (legacyKey, value) ->
            if (value is Int) editor.putInt(SiteDataKeys.fromLegacySiteColor(legacyKey), value)
        }
        if (!editor.commit()) return
        siteSettings.edit().clear().commit()
        siteColors.edit().clear().commit()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
