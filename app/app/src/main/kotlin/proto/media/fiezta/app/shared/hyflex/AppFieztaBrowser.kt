package proto.media.fiezta.app.shared.hyflex

import proto.media.fiezta.browser.BrowserSettings
import android.content.Context
import proto.media.fiezta.browser.AppPlugins
import proto.media.fiezta.browser.BrowserPreferences
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.support.plugins.model.PluginEnv
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.api.HyflexProfile

fun appFieztaBrowser(
    context: Context,
    env: PluginEnv,
    profile: HyflexProfile = HyflexProfile.PHONE,
    policy: HyflexPolicy = AppHyflexPolicy(context.applicationContext)
): FieztaBrowser {
    val appContext = context.applicationContext
    return FieztaBrowser(
        context = appContext,
        env = env,
        profile = profile,
        plugins = AppPlugins.source(appContext),
        preferences = object : BrowserPreferences {
            override fun isPluginOptionEnabled(key: String, default: Boolean) =
                BrowserSettings.isPluginOptionEnabled(appContext, key, default)
        },
        policy = policy,
        texts = AppHyflexTexts(appContext),
        theme = appHyflexTheme(appContext)
    )
}
