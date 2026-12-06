package proto.media.fiezta.app.features.domain.phone.update

import android.util.Log
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

object LatestReleaseSource {

    private const val TAG = "LatestReleaseSource"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/println/fiezta-d1/releases/latest"

    fun fetch(onJson: (String) -> Unit) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .build()
        OkHttpClient().newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.w(TAG, "update check failed", e)
            }

            override fun onResponse(call: Call, response: Response) {
                val json = response.use { if (it.isSuccessful) it.body?.string() else null } ?: return
                onJson(json)
            }
        })
    }
}
