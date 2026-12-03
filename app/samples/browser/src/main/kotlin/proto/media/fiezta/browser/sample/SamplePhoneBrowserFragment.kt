package proto.media.fiezta.browser.sample

import proto.media.fiezta.browser.AppPlugins
import proto.media.fiezta.browser.BrowserPreferences
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.FieztaBrowserPolicy
import proto.media.fiezta.browser.phone.PhoneBrowserFragment
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.hyflex.api.DefaultHyflexTexts
import proto.media.hyflex.api.HyflexProfile
import proto.media.hyflex.api.HyflexTheme

class SamplePhoneBrowserFragment : PhoneBrowserFragment() {

    override fun createBrowser(): FieztaBrowser {
        val context = requireContext().applicationContext
        return FieztaBrowser(
            context = context,
            env = PluginEnv.PHONE,
            profile = HyflexProfile.PHONE,
            plugins = AppPlugins.source(context),
            preferences = SamplePreferences,
            policy = FieztaBrowserPolicy(context),
            texts = DefaultHyflexTexts,
            theme = HyflexTheme.DARK
        )
    }

    private object SamplePreferences : BrowserPreferences {
        override fun isPluginOptionEnabled(key: String, default: Boolean) = default
    }
}
