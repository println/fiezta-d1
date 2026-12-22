package proto.media.fiezta.app.features.domain.phone.update

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.R
import proto.media.fiezta.app.features.domain.core.update.AppVersion
import proto.media.fiezta.app.features.domain.core.update.LatestRelease
import proto.media.fiezta.app.features.domain.core.update.ReleaseJson
import proto.media.fiezta.app.features.domain.core.update.UpdateCheck
import timber.log.Timber

class UpdateNotice(private val activity: Activity) {

    fun checkInBackground() {
        if (!UpdateNoticePreference.isEnabled(activity)) return Timber.tag(TAG).d("update check off")
        Timber.tag(TAG).d("update check started")
        LatestReleaseSource.fetch(::onLatestRelease)
    }

    private fun onLatestRelease(json: String) {
        val release = ReleaseJson.parse(json)
        if (release == null) {
            Timber.tag(TAG).w("unreadable release")
            return
        }
        if (!UpdateCheck.shouldNotify(BuildConfig.VERSION_NAME, release.tag)) {
            Timber.tag(TAG).d("up to date with ${release.tag}")
            return
        }
        Timber.tag(TAG).i("update found: ${release.tag}, running ${BuildConfig.VERSION_NAME}")
        activity.runOnUiThread { show(release) }
    }

    private fun show(release: LatestRelease) {
        if (activity.isFinishing || activity.isDestroyed) return
        val dontShowAgain = CheckBox(activity).apply { setText(R.string.update_dont_show_again) }
        AlertDialog.Builder(activity)
            .setTitle(R.string.update_available_title)
            .setMessage(activity.getString(R.string.update_available_message, AppVersion.parse(release.tag).toString()))
            .setView(padded(dontShowAgain))
            .setPositiveButton(R.string.update_available_download) { _, _ -> download(release.apkUrl) }
            .setNegativeButton(android.R.string.cancel, null)
            .setOnDismissListener { if (dontShowAgain.isChecked) UpdateNoticePreference.disable(activity) }
            .show()
    }

    private fun padded(checkBox: CheckBox): FrameLayout {
        val horizontal = (DIALOG_PADDING_DP * activity.resources.displayMetrics.density).toInt()
        return FrameLayout(activity).apply {
            setPadding(horizontal, 0, horizontal, 0)
            addView(checkBox)
        }
    }

    private fun download(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Timber.tag(TAG).w(e, "no browser for the update download")
            Toast.makeText(activity, R.string.update_no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val TAG = "UpdateNotice"
        const val DIALOG_PADDING_DP = 20
    }
}
