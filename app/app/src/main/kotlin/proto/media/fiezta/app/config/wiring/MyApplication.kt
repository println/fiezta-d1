package proto.media.fiezta.app.config.wiring

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import proto.media.fiezta.app.features.domain.car.media.AndroidAutoBrowseTree
import proto.media.fiezta.app.features.domain.car.player.CarSessionStore
import proto.media.fiezta.browser.SiteDataStore
import proto.media.fiezta.app.features.domain.mediaserver.PlaybackBrowserService
import proto.media.daybreak.server.MediaServer
import proto.media.fiezta.app.shared.media.AndroidMediaLog

class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        SiteDataStore.migrateLegacyFiles(this)
        mediaServer = createMediaServer()
        PlaybackBrowserService.browseTree = AndroidAutoBrowseTree(this, mediaServer)
        BookmarksDatabase.configure(this)
        Thread.setDefaultUncaughtExceptionHandler(MyExceptionHandler(this))
    }

    private fun createMediaServer(): MediaServer {
        val handler = Handler(Looper.getMainLooper())
        return MediaServer(
            clock = SystemClock::elapsedRealtime,
            scheduleAt = { atMillis, action -> handler.postDelayed(action, atMillis - SystemClock.elapsedRealtime()) },
            store = CarSessionStore(this),
            log = AndroidMediaLog
        )
    }

    companion object {
        lateinit var mediaServer: MediaServer
            private set
    }
}
