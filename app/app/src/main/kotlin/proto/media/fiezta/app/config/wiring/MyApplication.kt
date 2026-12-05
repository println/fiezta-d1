package proto.media.fiezta.app.config.wiring

import android.app.Application
import android.util.Log
import android.view.KeyEvent
import proto.media.fiezta.app.features.domain.car.browser.CarBrowserHolder
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.carEvents
import proto.media.fiezta.browser.sitedata.SiteDataStore
import proto.media.fiezta.player.PlayerService

class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        SiteDataStore.migrateLegacyFiles(this)
        BookmarksDatabase.configure(this)
        PlayerService.addKeyListener(::onPlayerKey)
        Thread.setDefaultUncaughtExceptionHandler(MyExceptionHandler(this))
    }

    private fun onPlayerKey(event: KeyEvent): Boolean {
        val browser = CarBrowserHolder.current ?: return false
        val inForeground = browser.hasWindowFocus()
        Log.i(TAG, "Player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browserInForeground=$inForeground")
        if (inForeground) {
            browser.dispatchKey(event)
            return true
        }
        return controlInBackground(browser, event)
    }

    private fun controlInBackground(browser: FieztaBrowser, event: KeyEvent): Boolean {
        val carEvent = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> CarEvent.MEDIA_NEXT
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> CarEvent.MEDIA_PREVIOUS
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> CarEvent.MEDIA_PLAY_PAUSE
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) browser.carEvents.publish(carEvent)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
