package proto.media.fiezta.browser.media

import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

internal data class PluginTrack(val url: String, val title: String, val artist: String, val artworkUrl: String, val ad: Boolean = false)

internal object PluginTrackJson {

    private const val TAG = "PluginTrackJson"

    fun parse(json: String): PluginTrack? = try {
        if (json == "null") null else trackOf(JSONObject(json))
    } catch (e: JSONException) {
        Timber.tag(TAG).w(e, "Unreadable plugin track")
        null
    }

    private fun trackOf(obj: JSONObject): PluginTrack? {
        val title = obj.optString("title", "")
        if (title.isEmpty()) return null
        return PluginTrack(obj.optString("url", ""), title, obj.optString("artist", ""), obj.optString("artwork", ""), obj.optBoolean("ad", false))
    }
}
