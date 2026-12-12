package proto.media.fiezta.browser.settings

import android.content.Context
import android.content.SharedPreferences
import proto.media.fiezta.browser.enhancements.AudioEffect
import proto.media.fiezta.browser.enhancements.AudioMode
import proto.media.fiezta.browser.enhancements.VideoEnhancement
import proto.media.fiezta.browser.enhancements.VideoLook

object BrowserSettings {
    const val KEY_AD_BLOCK = "pref_ad_block"
    const val KEY_THIRD_PARTY_COOKIES = "pref_third_party_cookies"
    const val KEY_PROTECTED_CONTENT = "pref_protected_content"
    const val KEY_SEARCH_SUGGESTIONS = "pref_search_suggestions"
    const val KEY_HOME_URL = "pref_home_url"
    const val DEFAULT_HOME_URL = "https://m.youtube.com"
    const val KEY_DEFAULT_FAVORITES_SEEDED = "pref_default_favorites_seeded"
    const val KEY_VOICE_PLUGIN = "pref_voice_plugin"
    const val KEY_PLUGIN_FEEDBACK = "pref_plugin_feedback"
    const val KEY_SITE_DATA_DEFAULTS_SEEDED = "pref_site_data_defaults_seeded"
    const val KEY_VIDEO_LOOK = "pref_video_look"
    const val KEY_VIDEO_TEMPERATURE = "pref_video_temperature"
    const val KEY_VIDEO_NIGHT_DIM = "pref_video_night_dim"
    const val KEY_AUDIO_MODE = "pref_audio_mode"
    const val KEY_AUDIO_EFFECT = "pref_audio_effect"
    const val KEY_AUDIO_DELAY_MILLIS = "pref_audio_delay_millis"
    const val KEY_ENHANCEMENTS_IN_CAR = "pref_enhancements_in_car"
    const val KEY_ENHANCEMENTS_ON_PHONE = "pref_enhancements_on_phone"
    val VIDEO_ENHANCEMENT_KEYS = setOf(KEY_VIDEO_LOOK, KEY_VIDEO_TEMPERATURE, KEY_VIDEO_NIGHT_DIM)
    val AUDIO_ENHANCEMENT_KEYS = setOf(KEY_AUDIO_MODE, KEY_AUDIO_EFFECT, KEY_AUDIO_DELAY_MILLIS)
    val ENHANCEMENT_KEYS = VIDEO_ENHANCEMENT_KEYS + AUDIO_ENHANCEMENT_KEYS + setOf(KEY_ENHANCEMENTS_IN_CAR, KEY_ENHANCEMENTS_ON_PHONE)

    fun isAdBlockEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AD_BLOCK, true)

    fun isThirdPartyCookiesAllowed(context: Context): Boolean = prefs(context).getBoolean(KEY_THIRD_PARTY_COOKIES, true)

    fun isProtectedContentAllowed(context: Context): Boolean = prefs(context).getBoolean(KEY_PROTECTED_CONTENT, true)

    fun isSearchSuggestionsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SEARCH_SUGGESTIONS, true)

    fun videoColorMatrix(context: Context, inCar: Boolean, nightMode: Boolean): FloatArray? {
        if (!areEnhancementsOn(context, inCar)) return null
        val prefs = prefs(context)
        return VideoEnhancement.colorMatrix(
            VideoLook.parse(prefs.getString(KEY_VIDEO_LOOK, null)),
            prefs.getInt(KEY_VIDEO_TEMPERATURE, 0),
            nightMode && prefs.getBoolean(KEY_VIDEO_NIGHT_DIM, false)
        )
    }

    fun audioChainJson(context: Context, inCar: Boolean): String? {
        if (!areEnhancementsOn(context, inCar)) return null
        val delayMillis = if (inCar) prefs(context).getInt(KEY_AUDIO_DELAY_MILLIS, 0) else 0
        val effect = AudioEffect.parse(prefs(context).getString(KEY_AUDIO_EFFECT, null))
        return AudioMode.parse(prefs(context).getString(KEY_AUDIO_MODE, null)).chainJson(delayMillis, effect)
    }

    fun resetEnhancements(context: Context, keys: Set<String>) {
        prefs(context).edit().apply { keys.forEach(::remove) }.apply()
    }

    private fun areEnhancementsOn(context: Context, inCar: Boolean): Boolean =
        if (inCar) prefs(context).getBoolean(KEY_ENHANCEMENTS_IN_CAR, true) else prefs(context).getBoolean(KEY_ENHANCEMENTS_ON_PHONE, false)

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
