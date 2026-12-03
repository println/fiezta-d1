package proto.media.fiezta.browser

import android.content.Context
import android.content.SharedPreferences

object BrowserSettings {
    const val KEY_AD_BLOCK = "pref_ad_block"
    const val KEY_THIRD_PARTY_COOKIES = "pref_third_party_cookies"
    const val KEY_PROTECTED_CONTENT = "pref_protected_content"
    const val KEY_STRIP_WV_UA = "pref_strip_wv_user_agent"
    const val KEY_SEARCH_SUGGESTIONS = "pref_search_suggestions"
    const val KEY_HOME_URL = "pref_home_url"
    const val DEFAULT_HOME_URL = "https://m.youtube.com"
    const val KEY_DEFAULT_FAVORITES_SEEDED = "pref_default_favorites_seeded"
    const val KEY_VOICE_PLUGIN = "pref_voice_plugin"
    const val KEY_PLUGIN_FEEDBACK = "pref_plugin_feedback"
    const val KEY_SITE_DATA_DEFAULTS_SEEDED = "pref_site_data_defaults_seeded"

    fun isAdBlockEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AD_BLOCK, true)

    fun isThirdPartyCookiesAllowed(context: Context): Boolean = prefs(context).getBoolean(KEY_THIRD_PARTY_COOKIES, true)

    fun isProtectedContentAllowed(context: Context): Boolean = prefs(context).getBoolean(KEY_PROTECTED_CONTENT, true)

    fun isStripWebViewUserAgent(context: Context): Boolean = prefs(context).getBoolean(KEY_STRIP_WV_UA, false)

    fun isSearchSuggestionsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SEARCH_SUGGESTIONS, true)

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    fun areDefaultFavoritesSeeded(context: Context): Boolean = prefs(context).getBoolean(KEY_DEFAULT_FAVORITES_SEEDED, false)

    fun markDefaultFavoritesSeeded(context: Context) {
        prefs(context).edit().putBoolean(KEY_DEFAULT_FAVORITES_SEEDED, true).apply()
    }

    fun areSiteDataDefaultsSeeded(context: Context): Boolean = prefs(context).getBoolean(KEY_SITE_DATA_DEFAULTS_SEEDED, false)

    fun markSiteDataDefaultsSeeded(context: Context) {
        prefs(context).edit().putBoolean(KEY_SITE_DATA_DEFAULTS_SEEDED, true).apply()
    }

    fun getHomeUrl(context: Context): String =
        prefs(context).getString(KEY_HOME_URL, DEFAULT_HOME_URL).takeUnless { it.isNullOrEmpty() } ?: DEFAULT_HOME_URL

    fun setHomeUrl(context: Context, url: String) {
        prefs(context).edit().putString(KEY_HOME_URL, url).apply()
    }

    fun isPluginFeedbackEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PLUGIN_FEEDBACK, true)

    fun setPluginFeedbackEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PLUGIN_FEEDBACK, enabled).apply()
    }

    fun getVoicePluginId(context: Context): String? =
        prefs(context).getString(KEY_VOICE_PLUGIN, null)?.takeIf { it.isNotEmpty() }

    fun setVoicePluginId(context: Context, pluginId: String?) {
        prefs(context).edit().putString(KEY_VOICE_PLUGIN, pluginId.orEmpty()).apply()
    }

    fun isPluginOptionEnabled(context: Context, key: String, default: Boolean): Boolean = prefs(context).getBoolean(key, default)

    fun setPluginOptionEnabled(context: Context, key: String, enabled: Boolean) {
        prefs(context).edit().putBoolean(key, enabled).apply()
    }
}
