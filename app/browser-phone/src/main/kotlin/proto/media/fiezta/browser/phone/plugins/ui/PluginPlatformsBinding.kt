package proto.media.fiezta.browser.phone.plugins.ui

import android.view.View
import proto.media.fiezta.support.plugins.manifest.PluginPlatforms
import proto.media.fiezta.browser.phone.R

fun View.bindPlatforms(platforms: PluginPlatforms) {
    findViewById<View>(R.id.plugin_runs_in_car).visibility = if (platforms.car) View.VISIBLE else View.GONE
    findViewById<View>(R.id.plugin_runs_on_phone).visibility = if (platforms.phone) View.VISIBLE else View.GONE
}
