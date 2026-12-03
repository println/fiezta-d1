package proto.media.fiezta.app.features.domain.phone.browser

import android.Manifest
import android.content.Intent
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import proto.media.fiezta.R
import proto.media.fiezta.app.features.domain.phone.settings.SettingsPhoneActivity
import proto.media.fiezta.app.features.domain.phone.warnings.AppWarningResolver
import proto.media.fiezta.app.features.domain.phone.warnings.AppWarningRows
import proto.media.fiezta.app.features.domain.phone.warnings.PhoneSetupProbe
import proto.media.fiezta.app.features.domain.phone.warnings.WarningsPhoneActivity
import proto.media.fiezta.app.shared.hyflex.appFieztaBrowser
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.phone.PhoneBrowserFragment
import proto.media.fiezta.browser.phone.PhoneBrowserMenu
import proto.media.fiezta.support.plugins.model.PluginEnv

class WebViewPhoneFragment : PhoneBrowserFragment() {

    private val microphoneRequest: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            warningResolver().onMicrophoneAnswered(granted)
            refreshWarnings()
        }

    override fun createBrowser(): FieztaBrowser = appFieztaBrowser(requireContext(), PluginEnv.PHONE)

    override val menu = object : PhoneBrowserMenu {
        override fun showWarnings() = startActivity(Intent(requireContext(), WarningsPhoneActivity::class.java))

        override fun showSettings() = startActivity(Intent(requireContext(), SettingsPhoneActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        refreshWarnings()
    }

    private fun refreshWarnings() {
        val homeWarnings = view?.findViewById<ViewGroup>(R.id.home_warnings) ?: return
        AppWarningRows.show(homeWarnings, PhoneSetupProbe.read(requireContext()).warnings) { warningResolver().resolve(it) }
    }

    private fun warningResolver(): AppWarningResolver =
        AppWarningResolver(requireActivity()) { microphoneRequest.launch(Manifest.permission.RECORD_AUDIO) }
}
