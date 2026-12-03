package proto.media.fiezta.app.features.domain.core.settings

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager

object SettingsUtils {

    const val KEY_DISABLE_NOTIFICATIONS = "pref_disable_notifications"
    const val KEY_RESTORE_LAST_URL = "pref_restore_last_url"
    const val KEY_UPDATE_NOTICE = "pref_update_notice"

    private fun prefs(context: Context): SharedPreferences {
        return PreferenceManager.getDefaultSharedPreferences(context)
    }

    fun isDisabledNotifications(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_DISABLE_NOTIFICATIONS, false)
    }

    fun isRestoreLastUrl(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_RESTORE_LAST_URL, true)
    }



    fun isUpdateNoticeEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_UPDATE_NOTICE, true)
    }

    fun disableUpdateNotice(context: Context) {
        prefs(context).edit().putBoolean(KEY_UPDATE_NOTICE, false).apply()
    }




}
