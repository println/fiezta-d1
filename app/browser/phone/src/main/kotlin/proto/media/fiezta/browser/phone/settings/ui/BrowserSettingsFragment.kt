package proto.media.fiezta.browser.phone.settings.ui

import proto.media.fiezta.browser.phone.plugins.ui.PluginsPhoneActivity
import proto.media.fiezta.browser.phone.siteinfo.ui.SiteStorageActivity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.preference.CheckBoxPreference
import android.preference.ListPreference
import android.preference.Preference
import android.preference.PreferenceFragment
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ImageSpan
import android.view.View
import android.widget.ListView
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.fiezta.browser.settings.car.CarBrowserSettings
import proto.media.fiezta.browser.phone.R

open class BrowserSettingsFragment : PreferenceFragment() {

    private val realtimeSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        refreshRealtimeSetting(key)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(arguments?.getInt(ARG_SCREEN_XML, R.xml.settings_browser) ?: R.xml.settings_browser)
        setupHomeUrlPreference()
        bindTopics()
        findPreference("topic_plugins")?.apply {
            title = textWithLeadingIcon(title, R.drawable.mozac_ic_extension_24, resources.getColor(R.color.primaryText, activity.theme), ImageSpan.ALIGN_BOTTOM)
            onPreferenceClickListener = Preference.OnPreferenceClickListener {
                startActivity(Intent(activity, PluginsPhoneActivity::class.java))
                true
            }
        }
        bindReset("pref_video_reset", BrowserSettings.VIDEO_ENHANCEMENT_KEYS)
        bindReset("pref_audio_reset", BrowserSettings.AUDIO_ENHANCEMENT_KEYS)
        findPreference("pref_site_storage")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            startActivity(Intent(activity, SiteStorageActivity::class.java))
            true
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (view.findViewById<View>(android.R.id.list) as? ListView)?.apply {
            divider = null
            dividerHeight = 0
        }
    }

    override fun onResume() {
        super.onResume()
        REALTIME_SETTING_KEYS.forEach { refreshRealtimeSetting(it) }
        preferenceScreen.sharedPreferences.registerOnSharedPreferenceChangeListener(realtimeSettingsListener)
    }

    override fun onPause() {
        preferenceScreen.sharedPreferences.unregisterOnSharedPreferenceChangeListener(realtimeSettingsListener)
        super.onPause()
    }

    protected open fun bindTopics() {
        bindTopic("topic_general", R.xml.settings_general, R.string.settings_topic_general_title)
        bindTopic("topic_privacy", R.xml.settings_privacy, R.string.settings_topic_privacy_title)
        bindTopic("topic_car_general", R.xml.settings_car_general, R.string.settings_topic_car_general_title)
        bindTopic("topic_enhancements", R.xml.settings_enhancements, R.string.settings_topic_enhancements_title)
        bindTopic("topic_video_enhancements", R.xml.settings_video_enhancements, R.string.settings_topic_video_enhancements_title)
        bindTopic("topic_audio_enhancements", R.xml.settings_audio_enhancements, R.string.settings_topic_audio_enhancements_title)
    }

    private fun bindReset(key: String, enhancementKeys: Set<String>) {
        findPreference(key)?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            BrowserSettings.resetEnhancements(activity, enhancementKeys)
            activity.recreate()
            true
        }
    }

    protected fun bindTopic(key: String, @XmlRes screenXml: Int, @StringRes title: Int) {
        findPreference(key)?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            startActivity(BrowserSettingsActivity.newIntent(activity, (activity as BrowserSettingsActivity).javaClass, screenXml, title))
            true
        }
    }

    protected fun textWithLeadingIcon(text: CharSequence, iconRes: Int, tintColor: Int, alignment: Int): CharSequence {
        val icon = resources.getDrawable(iconRes, activity.theme).mutate()
        val size = (resources.displayMetrics.density * ICON_SIZE_DP).toInt()
        icon.setBounds(0, 0, size, size)
        icon.setTint(tintColor)
        return SpannableString("  $text").apply {
            setSpan(ImageSpan(icon, alignment), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun setupHomeUrlPreference() {
        val homeUrl = findPreference(BrowserSettings.KEY_HOME_URL) ?: return
        homeUrl.summary = BrowserSettings.getHomeUrl(activity)
        homeUrl.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { preference, newValue ->
            preference.summary = (newValue as String?).takeUnless { it.isNullOrEmpty() } ?: BrowserSettings.DEFAULT_HOME_URL
            true
        }
    }

    private fun refreshRealtimeSetting(key: String?) {
        when (key) {
            CarBrowserSettings.KEY_ZOOM ->
                (findPreference(key) as? ListPreference)?.value = CarBrowserSettings.getZoomPercent(activity).toString()
            CarBrowserSettings.KEY_CAR_TOOLBAR_POSITION ->
                (findPreference(key) as? ListPreference)?.value = CarBrowserSettings.getCarToolbarPosition(activity)
            CarBrowserSettings.KEY_CAR_STEERING_WHEEL_SIDE ->
                (findPreference(key) as? ListPreference)?.value = CarBrowserSettings.getCarSteeringWheelSide(activity).value
            CarBrowserSettings.KEY_CAR_TOOLBAR_AUTO_HIDE ->
                (findPreference(key) as? CheckBoxPreference)?.isChecked = CarBrowserSettings.isCarToolbarAutoHide(activity)
            CarBrowserSettings.KEY_CAR_BOOKMARKS_BAR ->
                (findPreference(key) as? CheckBoxPreference)?.isChecked = CarBrowserSettings.isCarBookmarksBarVisible(activity)
        }
    }

    companion object {
        const val ARG_SCREEN_XML = "screen_xml"
        private const val ICON_SIZE_DP = 18
        private val REALTIME_SETTING_KEYS = listOf(
            CarBrowserSettings.KEY_ZOOM,
            CarBrowserSettings.KEY_CAR_TOOLBAR_POSITION,
            CarBrowserSettings.KEY_CAR_STEERING_WHEEL_SIDE,
            CarBrowserSettings.KEY_CAR_TOOLBAR_AUTO_HIDE,
            CarBrowserSettings.KEY_CAR_BOOKMARKS_BAR
        )
    }
}
