package proto.media.fiezta.app.features.domain.phone.update

import android.content.Context
import android.preference.PreferenceManager

object UpdateNoticePreference {

    private const val KEY = "pref_update_notice"

    fun isEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY, true)

    fun disable(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(KEY, false).apply()
    }
}
