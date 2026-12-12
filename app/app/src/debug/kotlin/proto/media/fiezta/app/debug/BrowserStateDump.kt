package proto.media.fiezta.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONObject
import proto.media.fiezta.browser.FieztaBrowsers
import timber.log.Timber

class BrowserStateDump : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val browser = FieztaBrowsers.car.current
        val state = JSONObject().put("created", browser != null)
        if (browser != null) {
            val page = browser.page
            state
                .put("presence", browser.presence.name)
                .put("url", browser.navigation.url)
                .put("playing", browser.media.isPlaying)
                .put("fullscreen", page.fullscreen.isFullscreen)
                .put("zoom", page.zoom?.percent?.value)
                .put("aspectRatio", page.aspectRatio?.value?.value?.name)
                .put("keyboardField", page.keyboard?.field?.value)
                .put("adblockBlocked", page.adblock.blocked.value)
                .put("voice", browser.voice.state.value.name)
        }
        Timber.tag(TAG).i(state.toString())
    }

    private companion object {
        const val TAG = "BrowserState"
    }
}
