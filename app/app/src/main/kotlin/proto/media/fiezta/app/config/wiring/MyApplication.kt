package proto.media.fiezta.app.config.wiring

import android.app.Application
import android.util.Log
import android.view.KeyEvent
import proto.media.fiezta.app.features.domain.car.browser.CarBrowserHolder
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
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
        val browser = CarBrowserHolder.current?.takeIf { it.hasWindowFocus() }
        Log.i(TAG, "Player key ${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action} browserInForeground=${browser != null}")
        browser ?: return false
        browser.dispatchKey(event)
        return true
    }

    private companion object {
        const val TAG = "PlayerKeys"
    }
}
