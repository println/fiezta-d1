package proto.media.fiezta.browser.car.phonelink

import proto.media.fiezta.browser.car.R

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.support.v4.app.NotificationCompat
import android.support.v4.app.NotificationManagerCompat
import android.support.v4.content.ContextCompat
import android.widget.Toast
import proto.media.hyflex.HyflexBrowser
import timber.log.Timber

object PhoneLinkNotification {

    private const val TAG = "PhoneLinkNotification"
    private const val CHANNEL_ID = "external_links"
    private const val ID = 2
    private const val EXTRA_URL = "url"

    fun post(context: Context, url: String): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            Timber.tag(TAG).d("notifications disabled, link not sent to the phone")
            return false
        }
        ensureChannel(context)
        val open = Intent(context, OpenLinkActivity::class.java).putExtra(EXTRA_URL, url)
        val contentIntent = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setColor(ContextCompat.getColor(context, R.color.brandPrimary))
            .setContentTitle(context.getString(R.string.phone_link_notification_title))
            .setContentText(url)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(ID, notification)
        return true
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.phone_link_channel_name), NotificationManager.IMPORTANCE_HIGH)
        )
    }

    class OpenLinkActivity : Activity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val url = intent.getStringExtra(EXTRA_URL)
            if (url == null || !HyflexBrowser.openOnDevice(this, url)) {
                Toast.makeText(this, R.string.phone_link_app_missing, Toast.LENGTH_LONG).show()
            }
            finish()
        }
    }
}
