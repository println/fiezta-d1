package proto.media.fiezta.app.features.domain.phone.settings

import android.preference.PreferenceFragment
import proto.media.fiezta.R
import proto.media.fiezta.browser.phone.settings.ui.BrowserSettingsActivity

class SettingsPhoneActivity : BrowserSettingsActivity() {

    override val indexXml: Int = R.xml.settings

    override fun createFragment(): PreferenceFragment = SettingsPhoneFragment()
}
