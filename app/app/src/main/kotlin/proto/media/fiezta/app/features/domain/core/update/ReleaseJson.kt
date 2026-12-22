package proto.media.fiezta.app.features.domain.core.update

import org.json.JSONException
import org.json.JSONObject

data class LatestRelease(val tag: String, val apkUrl: String)

object ReleaseJson {

    private const val DOWNLOAD_PREFIX = "https://github.com/println/fiezta-d1/releases/download/"

    fun parse(json: String): LatestRelease? = try {
        val release = JSONObject(json)
        findApkUrl(release)?.let { LatestRelease(release.getString("tag_name"), it) }
    } catch (e: JSONException) {
        null
    }

    private fun findApkUrl(release: JSONObject): String? {
        val assets = release.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val url = assets.getJSONObject(i).getString("browser_download_url")
            if (url.startsWith(DOWNLOAD_PREFIX) && url.endsWith(".apk")) return url
        }
        return null
    }
}
