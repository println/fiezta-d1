package proto.media.fiezta.app.features.domain.phone.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.preference.Preference
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.widget.Toast
import androidx.core.os.ConfigurationCompat
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.R
import proto.media.fiezta.app.features.domain.core.settings.DonatePage
import proto.media.fiezta.app.support.system.UnlockUtils
import proto.media.fiezta.browser.phone.settings.ui.BrowserSettingsFragment
import timber.log.Timber

class SettingsPhoneFragment : BrowserSettingsFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        highlightDonateTopic()
        findPreference("pref_unlock")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            UnlockUtils.unlock(activity)
            true
        }
        findPreference("pref_donate_page")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            openDonatePage()
            true
        }
        setupDonateHeader()
        findPreference("pref_app_version")?.title =
            getString(R.string.version).trim() + " " + BuildConfig.VERSION_NAME + " · " + BuildConfig.VERSION_CODENAME
    }

    override fun bindTopics() {
        super.bindTopics()
        bindTopic("topic_hack", R.xml.settings_hack, R.string.settings_topic_hack_title)
        bindTopic("topic_donate", R.xml.settings_donate, R.string.settings_topic_donate_title)
        bindTopic("topic_about", R.xml.settings_about, R.string.settings_topic_about_title)
    }

    private fun setupDonateHeader() {
        val header = findPreference("pref_donate_header") ?: return
        val reasons = listOf(
            R.string.settings_donate_reason_free,
            R.string.settings_donate_reason_no_ads,
            R.string.settings_donate_reason_no_telemetry
        )
        header.summary = SpannableStringBuilder().apply {
            reasons.forEach { append(donateReasonLine(it)).append("\n") }
            append("\n").append(getString(R.string.settings_donate_purpose))
        }
    }

    private fun donateReasonLine(textRes: Int): CharSequence =
        textWithLeadingIcon(
            getString(textRes),
            R.drawable.donate_reason_check,
            resources.getColor(R.color.brandSecondary, activity.theme),
            ImageSpan.ALIGN_BASELINE
        )

    private fun openDonatePage() {
        val language = ConfigurationCompat.getLocales(resources.configuration)[0]?.language.orEmpty()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DonatePage.urlFor(language)))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Timber.tag(TAG).w(e, "no browser for the donate page")
            Toast.makeText(activity, R.string.settings_donate_no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val TAG = "SettingsPhoneFragment"
    }

    private fun highlightDonateTopic() {
        val donate = findPreference("topic_donate") ?: return
        val color = resources.getColor(R.color.brandSecondary, activity.theme)
        donate.title = SpannableString(donate.title).apply {
            setSpan(ForegroundColorSpan(color), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
