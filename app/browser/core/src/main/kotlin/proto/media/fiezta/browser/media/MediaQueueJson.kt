package proto.media.fiezta.browser.media

import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

internal object MediaQueueJson {

    private const val TAG = "MediaQueueJson"

    fun parse(json: String): BrowserMediaQueue = try {
        if (json == "null") BrowserMediaQueue.EMPTY else queueOf(JSONObject(json))
    } catch (e: JSONException) {
        Timber.tag(TAG).w(e, "Unreadable media queue")
        BrowserMediaQueue.EMPTY
    }

    private fun queueOf(obj: JSONObject): BrowserMediaQueue {
        val entries = obj.optJSONArray("entries")
        return BrowserMediaQueue(
            title = obj.optString("title", ""),
            shape = shapeOf(obj.optString("shape", "")),
            cursor = obj.optInt("cursor", -1),
            entries = (0 until (entries?.length() ?: 0)).map { entryOf(entries!!.getJSONObject(it)) }
        )
    }

    private fun entryOf(entry: JSONObject) = BrowserMediaQueue.Entry(
        title = entry.optString("title", ""),
        subtitle = entry.optString("subtitle", ""),
        artworkUrl = entry.optString("artwork", ""),
        url = entry.optString("url", "")
    )

    private fun shapeOf(shape: String) = when (shape) {
        "list" -> BrowserMediaQueue.Shape.LIST
        "stream" -> BrowserMediaQueue.Shape.STREAM
        else -> BrowserMediaQueue.Shape.NONE
    }
}
